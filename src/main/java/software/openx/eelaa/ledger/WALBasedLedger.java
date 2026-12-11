/*
 * Copyright 2026 Alireza Pourtaghi <lirezap@protonmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package software.openx.eelaa.ledger;

import jdk.jfr.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.openx.eelaa.lz4.LZ4;
import software.openx.eelaa.storage.ThreadConfinedAtomicFile;

import java.lang.foreign.Arena;
import java.util.ArrayList;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;

import static java.lang.foreign.MemorySegment.NULL;
import static java.util.concurrent.TimeUnit.SECONDS;
import static software.openx.eelaa.ledger.LedgerConfig.TRANSACTION_ID_REQUIRED_BACKOFF_MS;
import static software.openx.eelaa.util.MemorySegmentUtil.*;

/**
 * WAL based crash-safe monetary general ledger implementation.
 *
 * @author Alireza Pourtaghi
 */
final class WALBasedLedger extends Ledger {
    private static final Logger logger = LoggerFactory.getLogger(WALBasedLedger.class);

    private final ThreadConfinedAtomicFile transactionsFile;
    private final GLFileSynchronizer glFileSynchronizer;

    private WALBasedLedger(final ExecutorService executor, final Processor processor, final LZ4 lz4,
                           final ThreadConfinedAtomicFile transactionsFile,
                           final GLFileSynchronizer glFileSynchronizer) {

        super(executor, processor, lz4);
        this.transactionsFile = transactionsFile;
        this.glFileSynchronizer = glFileSynchronizer;
    }

    public static Ledger newInstance(final LedgerConfig ledgerConfig, final LZ4 lz4,
                                     final int databaseSizeGBs) throws Exception {

        // Bounded queue executor with abort policy.
        final var queue = new ArrayBlockingQueue<Runnable>(ledgerConfig.getExecutorMaxWaitQueueSize());
        final var executor = new ThreadPoolExecutor(1, 1, 0L, SECONDS, queue);
        final var processor = Processor.newInstance(ledgerConfig);
        final var transactionsFile = ThreadConfinedAtomicFile.newInstance(
                // EELAAWAL magic number: 0x4C415741414C4545L
                ledgerConfig.getDataDirectoryPath().resolve("transactions.gl"), 0x4C415741414C4545L, 10000).get();

        final var glFileSynchronizer = GLFileSynchronizer.newInstance(
                ledgerConfig, lz4, transactionsFile, databaseSizeGBs);

        glFileSynchronizer.start();

        while (!glFileSynchronizer.isInSync().get()) {
            logger.info("Syncing GL file ...");
            Thread.sleep(500);
        }

        // For safety.
        Thread.sleep(TRANSACTION_ID_REQUIRED_BACKOFF_MS + 1000);
        return new WALBasedLedger(executor, processor, lz4, transactionsFile, glFileSynchronizer);
    }

    @Override
    public CompletableFuture<Transaction> fetchTransaction(final int ledger, final String id) {
        return super.fetchTransaction(ledger, id).thenApplyAsync(fetchedTransaction -> {
            if (fetchedTransaction == null) {
                final var event = new FetchWALBasedTransaction();

                event.begin();
                try (final var arena = Arena.ofConfined()) {
                    final var lmdbManager = glFileSynchronizer.getLmdbManager();
                    final var transactionsDbi = glFileSynchronizer.getTransactionsDbi();

                    final var storedTransaction =
                            lmdbManager.get(transactionsDbi, arena.allocateFrom(ledger + ":" + id), arena);

                    if (storedTransaction != NULL) {
                        final var transaction = Transaction.DESERIALIZER.deserialize(storedTransaction);
                        event.end();

                        event.found = true;
                        event.commit();
                        return transaction;
                    }
                }
                event.commit();
            }

            return fetchedTransaction;
        }, getExecutor());
    }

    @Override
    public ArrayList<Transaction> fetchRecordsStatement(final long fromRecord, final int size) {
        final var event = new FetchWALBasedRecordsStatement();

        event.begin();
        final var recordsStatement = super.fetchRecordsStatement(
                glFileSynchronizer.getLmdbManager(),
                glFileSynchronizer.getTransactionsDbi(),
                glFileSynchronizer.getLedgersDbi(),
                fromRecord, size);
        event.end();

        return recordsStatement;
    }

    @Override
    void loadWallets() {
        super.loadWallets(logger, glFileSynchronizer.getLmdbManager(), glFileSynchronizer.getWalletsDbi());
    }

    @Override
    boolean persist(final Transaction... transactions) {
        try (final var arena = Arena.ofShared()) {
            var allocationSize = 0L;
            for (final var transaction : transactions) {
                if (transaction != null && !transaction.is_failed()) {
                    final var encoded = transaction.serialize(arena);
                    transaction.set_memoryPointer(encoded);
                    allocationSize = Math.addExact(allocationSize, encoded.byteSize());
                }
            }

            if (allocationSize == 0) {
                // Nothing to append.
                return true;
            }

            final var memory = arena.allocate(allocationSize);
            var position = 0L;
            for (final var transaction : transactions) {
                if (transaction != null && !transaction.is_failed()) {
                    position = putMemory(memory, position, transaction.get_memoryPointer());
                }
            }

            final var headerSize = 10;
            final var requiredCompressionSize = getLz4().compressBound((int) memory.byteSize());
            final var compressionMemory = arena.allocate(headerSize + requiredCompressionSize);

            final var compressionSize = getLz4().compressDefault(
                    memory,
                    compressionMemory.asSlice(headerSize),
                    (int) memory.byteSize(),
                    requiredCompressionSize);

            if (compressionSize == 0) {
                throw new RuntimeException("compression failed!");
            }

            position = putByteLE(compressionMemory, 0, (byte) 0b00000001);
            position = putByteLE(compressionMemory, position, (byte) 0b00000001);
            position = putIntLE(compressionMemory, position, Math.addExact(4, compressionSize));
            putIntLE(compressionMemory, position, (int) memory.byteSize());

            transactionsFile.append(compressionMemory.asSlice(0, headerSize + compressionSize)).get();
            return true;
        } catch (final Throwable cause) {
            // We must return back the transferred balances of in-memory wallets.
            getProcessor().reverseBalancesOfSucceededTransactions(transactions);

            logger.error("{}", cause.getMessage(), cause);
            return false;
        }
    }

    @Override
    public void close() throws Exception {
        glFileSynchronizer.close();
        transactionsFile.close();
        super.close();
    }

    @Name("software.openx.FetchWALBasedTransaction")
    @Label("Fetch Transaction Method")
    @Category({"Eelaa", "WALBasedLedger", "Performance", "Storage"})
    @Threshold("5 ms")
    @StackTrace(false)
    private static final class FetchWALBasedTransaction extends Event {
        public boolean found;
    }

    @Name("software.openx.FetchWALBasedRecordsStatement")
    @Label("Records Statement Method")
    @Category({"Eelaa", "WALBasedLedger", "Performance", "Storage"})
    @Threshold("5 ms")
    @StackTrace(false)
    private static final class FetchWALBasedRecordsStatement extends Event {
    }
}
