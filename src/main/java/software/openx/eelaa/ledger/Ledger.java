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

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import jdk.jfr.*;
import org.slf4j.Logger;
import software.openx.eelaa.lmdb.LMDBManager;
import software.openx.eelaa.lz4.LZ4;

import java.lang.foreign.Arena;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

import static java.lang.foreign.MemorySegment.NULL;
import static java.lang.foreign.ValueLayout.JAVA_LONG;
import static java.util.concurrent.TimeUnit.SECONDS;
import static software.openx.eelaa.lmdb.LMDBFlags.MDB_RDONLY;

/**
 * Lock-free, high performance and in-memory monetary general ledger implementation.
 *
 * @author Alireza Pourtaghi
 */
public sealed abstract class Ledger implements AutoCloseable permits LMDBBasedLedger, WALBasedLedger {
    private final ExecutorService executor;
    private final Processor processor;
    private final LZ4 lz4;

    Ledger(final ExecutorService executor, final Processor processor, final LZ4 lz4) {
        this.executor = executor;
        this.processor = processor;
        this.lz4 = lz4;
    }

    public static Ledger newInstance(final LedgerConfig ledgerConfig, final LZ4 lz4,
                                     final int databaseSizeGBs) throws Exception {

        final var ledger = LMDBBasedLedger.newInstance(ledgerConfig, lz4, databaseSizeGBs);
        ledger.getExecutor().submit(() -> ledger.loadWallets()).get();

        return ledger;
    }

    public static Ledger newFastInstance(final LedgerConfig ledgerConfig, final LZ4 lz4,
                                         final int databaseSizeGBs) throws Exception {

        final var ledger = WALBasedLedger.newInstance(ledgerConfig, lz4, databaseSizeGBs);
        ledger.getExecutor().submit(() -> ledger.loadWallets()).get();

        return ledger;
    }

    public final CompletableFuture<Boolean> process(final Transaction... transactions) {
        return CompletableFuture.supplyAsync(() -> {
            final var event = new ProcessBatchEvent();

            event.begin();
            processor.process(transactions);
            final var persisted = persist(transactions);
            event.end();

            if (event.shouldCommit()) {
                event.batchSize = transactions.length;
                event.persisted = persisted;
                event.commit();
            }

            return persisted ? Boolean.TRUE : Boolean.FALSE;
        }, executor);
    }

    public final CompletableFuture<Boolean> processAtomically(final Transaction... transactions) {
        return CompletableFuture.supplyAsync(() -> {
            final var event = new ProcessBatchAtomicallyEvent();

            event.begin();
            if (processor.processAtomically(transactions)) {
                final var persisted = persist(transactions);
                event.end();

                if (event.shouldCommit()) {
                    event.batchSize = transactions.length;
                    event.persisted = persisted;
                    event.commit();
                }

                return persisted ? Boolean.TRUE : Boolean.FALSE;
            }
            event.end();

            if (event.shouldCommit()) {
                event.batchSize = transactions.length;
                event.persisted = false;
                event.commit();
            }

            return Boolean.TRUE;
        }, executor);
    }

    public final CompletableFuture<ObjectOpenHashSet<Wallet>> fetchAccount(final int ledger, final long account) {
        return CompletableFuture.supplyAsync(() -> {
            final var event = new FetchAccountEvent();

            event.begin();
            final var fetchAccount = processor.fetchAccount(ledger, account);
            event.commit();

            return fetchAccount;
        }, executor);
    }

    public final CompletableFuture<Wallet> fetchWallet(final int ledger, final long account, final int wallet) {
        return CompletableFuture.supplyAsync(() -> {
            final var event = new FetchWalletEvent();

            event.begin();
            final var fetchedWallet = processor.fetchWallet(ledger, account, wallet);
            event.commit();

            return fetchedWallet;
        }, executor);
    }

    public CompletableFuture<Transaction> fetchTransaction(final int ledger, final String id) {
        return CompletableFuture.supplyAsync(() -> {
            final var event = new FetchTransactionEvent();

            event.begin();
            final var fetchedTransaction = processor.fetchTransaction(ledger, id);
            event.commit();

            return fetchedTransaction;
        }, executor);
    }

    public abstract ArrayList<Transaction> fetchRecordsStatement(final long fromRecord, final int size);

    abstract void loadWallets();

    abstract boolean persist(final Transaction... transactions);

    final ArrayList<Transaction> fetchRecordsStatement(final LMDBManager lmdbManager, final int transactionsDbi,
                                                       final int ledgersDbi, final long fromRecord, final int size) {

        try (final var arena = Arena.ofConfined()) {
            final var txn = lmdbManager.newTxn(arena, NULL, MDB_RDONLY);
            try {
                final var cursor = lmdbManager.newCursor(txn, ledgersDbi, arena);
                try {
                    final var recordNumber = arena.allocateFrom(JAVA_LONG, 0);
                    recordNumber.set(JAVA_LONG, 0, fromRecord);

                    final var ledgers = new ArrayList<Transaction>(size);
                    var transactionKey = lmdbManager.setCursorAt(cursor, recordNumber, arena);
                    while (transactionKey != NULL && ledgers.size() < size) {
                        final var storedTransaction = lmdbManager.get(txn, transactionsDbi, transactionKey, arena);
                        ledgers.add(Transaction.DESERIALIZER.deserialize(storedTransaction));
                        transactionKey = lmdbManager.iterate(cursor, arena);
                    }

                    return ledgers;
                } finally {
                    lmdbManager.closeCursor(cursor);
                }
            } finally {
                lmdbManager.commitTxn(txn);
            }
        }
    }

    final void loadWallets(final Logger logger, final LMDBManager lmdbManager, final int walletsDbi) {
        logger.info("Loading wallets into ledger ...");
        try (final var arena = Arena.ofConfined()) {
            final var txn = lmdbManager.newTxn(arena, NULL, MDB_RDONLY);
            try {
                final var cursor = lmdbManager.newCursor(txn, walletsDbi, arena);
                try {
                    var wallets = new ArrayList<Wallet>(100_000);
                    var wallet = lmdbManager.iterate(cursor, arena);
                    while (wallet != NULL) {
                        wallets.add(Wallet.DESERIALIZER.deserialize(wallet));
                        if (wallets.size() == 100_000) {
                            getProcessor().loadWallets(wallets);
                            logger.info("Loaded {} wallets into ledger successfully", wallets.size());
                            wallets = new ArrayList<>(100_000);
                        }

                        wallet = lmdbManager.iterate(cursor, arena);
                    }

                    if (!wallets.isEmpty()) {
                        getProcessor().loadWallets(wallets);
                        logger.info("Loaded {} wallets into ledger successfully", wallets.size());
                    }
                } finally {
                    lmdbManager.closeCursor(cursor);
                }
            } finally {
                lmdbManager.commitTxn(txn);
            }
        }
    }

    final ExecutorService getExecutor() {
        return executor;
    }

    final Processor getProcessor() {
        return processor;
    }

    final LZ4 getLz4() {
        return lz4;
    }

    @Override
    public void close() throws Exception {
        executor.shutdown();
        if (!executor.awaitTermination(60, SECONDS)) {
            // Safe to ignore runnable list!
            executor.shutdownNow();
        }
    }

    @Name("software.openx.ProcessBatch")
    @Label("Process Method")
    @Category({"Eelaa", "Ledger", "Performance", "Storage"})
    @Threshold("10 ms")
    @StackTrace(false)
    private static final class ProcessBatchEvent extends Event {
        @Label("Batch Size")
        public int batchSize;

        @Label("Persistence Result")
        public boolean persisted;
    }

    @Name("software.openx.ProcessBatchAtomically")
    @Label("Process Atomically Method")
    @Category({"Eelaa", "Ledger", "Performance", "Storage"})
    @Threshold("10 ms")
    @StackTrace(false)
    private static final class ProcessBatchAtomicallyEvent extends Event {
        @Label("Batch Size")
        public int batchSize;

        @Label("Persistence Result")
        public boolean persisted;
    }

    @Name("software.openx.FetchAccount")
    @Label("Fetch Account Method")
    @Category({"Eelaa", "Ledger", "Performance", "Memory"})
    @Threshold("1 ms")
    @StackTrace(false)
    private static final class FetchAccountEvent extends Event {
    }

    @Name("software.openx.FetchWallet")
    @Label("Fetch Wallet Method")
    @Category({"Eelaa", "Ledger", "Performance", "Memory"})
    @Threshold("1 ms")
    @StackTrace(false)
    private static final class FetchWalletEvent extends Event {
    }

    @Name("software.openx.FetchTransaction")
    @Label("Fetch Transaction Method")
    @Category({"Eelaa", "Ledger", "Performance", "Memory"})
    @Threshold("1 ms")
    @StackTrace(false)
    private static final class FetchTransactionEvent extends Event {
    }
}
