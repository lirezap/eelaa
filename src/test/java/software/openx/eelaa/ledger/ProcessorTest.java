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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author Alireza Pourtaghi
 */
public class ProcessorTest {

    @Test
    public void testProcessNullSafety() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                1,
                "");

        var t2 = new Transaction(
                1,
                1, 2,
                1, 3,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                1,
                0,
                "");

        processor.process(t1, null, t2);
        assertEquals(-1, processor.fetchWallet(1, 1, 1).getBalance());
        assertEquals(0, processor.fetchWallet(1, 1, 2).getBalance());
        assertEquals(1, processor.fetchWallet(1, 1, 3).getBalance());
    }

    @Test
    public void testProcessAtomicallyNullSafety() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                1,
                "");

        var t2 = new Transaction(
                1,
                1, 2,
                1, 3,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                1,
                0,
                "");

        assertTrue(processor.processAtomically(t1, null, t2));
        assertEquals(-1, processor.fetchWallet(1, 1, 1).getBalance());
        assertEquals(0, processor.fetchWallet(1, 1, 2).getBalance());
        assertEquals(1, processor.fetchWallet(1, 1, 3).getBalance());
    }

    @Test
    public void testIdExistence() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                null,
                "IRR",
                0,
                0,
                "");

        var t2 = new Transaction(
                1,
                1, 1,
                1, 2,
                "",
                "IRR",
                0,
                0,
                "");

        var t3 = new Transaction(
                1,
                1, 1,
                1, 2,
                "012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789123456789",
                "IRR",
                0,
                0,
                "");

        processor.process(t1, t2, t3);
        assertTrue(t1.is_failed());
        assertEquals("id.not_valid", t1.get_failReason());

        assertTrue(t2.is_failed());
        assertEquals("id.not_valid", t2.get_failReason());

        assertTrue(t3.is_failed());
        assertEquals("id.not_valid", t3.get_failReason());
    }

    @Test
    public void testLedgerValidation() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                0,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                0,
                0,
                "");

        var t2 = new Transaction(
                -1,
                1, 1,
                1, 2,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                0,
                0,
                "");

        processor.process(t1, t2);
        assertTrue(t1.is_failed());
        assertEquals("ledger.not_valid", t1.get_failReason());

        assertTrue(t2.is_failed());
        assertEquals("ledger.not_valid", t2.get_failReason());
    }

    @Test
    public void testSourceAccountValidation() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                0, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                0,
                0,
                "");

        var t2 = new Transaction(
                1,
                -1, 1,
                1, 2,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                0,
                0,
                "");

        processor.process(t1, t2);
        assertTrue(t1.is_failed());
        assertEquals("sourceAccount.not_valid", t1.get_failReason());

        assertTrue(t2.is_failed());
        assertEquals("sourceAccount.not_valid", t2.get_failReason());
    }

    @Test
    public void testSourceWalletValidation() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 0,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                0,
                0,
                "");

        processor.process(t1);
        assertTrue(t1.is_failed());
        assertEquals("sourceWallet.not_valid", t1.get_failReason());
    }

    @Test
    public void testDestinationAccountValidation() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                0, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                0,
                0,
                "");

        var t2 = new Transaction(
                1,
                1, 1,
                -1, 2,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                0,
                0,
                "");

        processor.process(t1, t2);
        assertTrue(t1.is_failed());
        assertEquals("destinationAccount.not_valid", t1.get_failReason());

        assertTrue(t2.is_failed());
        assertEquals("destinationAccount.not_valid", t2.get_failReason());
    }

    @Test
    public void testDestinationWalletValidation() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 0,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                0,
                0,
                "");

        processor.process(t1);
        assertTrue(t1.is_failed());
        assertEquals("destinationWallet.not_valid", t1.get_failReason());
    }

    @Test
    public void testTransactionValidation() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 1,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                0,
                0,
                "");

        processor.process(t1);
        assertTrue(t1.is_failed());
        assertEquals("transaction.not_valid", t1.get_failReason());
    }

    @Test
    public void testIdFormatValidation() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                "|",
                "IRR",
                0,
                0,
                "");

        var t2 = new Transaction(
                1,
                1, 1,
                1, 2,
                ":",
                "IRR",
                0,
                0,
                "");

        var t3 = new Transaction(
                1,
                1, 1,
                1, 2,
                "a:",
                "IRR",
                0,
                0,
                "");

        var t4 = new Transaction(
                1,
                1, 1,
                1, 2,
                "1:",
                "IRR",
                0,
                0,
                "");

        var t5 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%s:", System.currentTimeMillis() + 1000),
                "IRR",
                0,
                0,
                "");

        processor.process(t1);
        assertTrue(t1.is_failed());
        assertEquals("id.ts_part_not_valid", t1.get_failReason());

        processor.process(t2);
        assertTrue(t2.is_failed());
        assertEquals("id.not_valid", t2.get_failReason());

        processor.process(t3);
        assertTrue(t3.is_failed());
        assertEquals("id.ts_part_not_valid", t3.get_failReason());

        processor.process(t4);
        assertTrue(t4.is_failed());
        assertEquals("id.ts_part_not_valid", t4.get_failReason());

        processor.process(t5);
        assertTrue(t5.is_failed());
        assertEquals("id.ts_part_not_valid", t5.get_failReason());
    }

    @Test
    public void testCurrencyValidation() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                null,
                0,
                0,
                "");

        var t2 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:2", System.currentTimeMillis()),
                "",
                0,
                0,
                "");

        var t3 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:3", System.currentTimeMillis()),
                "ABCDEFGHABCDEFGHABCDEFGHABCDEFGHA",
                0,
                0,
                "");

        processor.process(t1, t2, t3);
        assertTrue(t1.is_failed());
        assertEquals("currency.not_valid", t1.get_failReason());

        assertTrue(t2.is_failed());
        assertEquals("currency.not_valid", t2.get_failReason());

        assertTrue(t3.is_failed());
        assertEquals("currency.not_valid", t3.get_failReason());
    }

    @Test
    public void testAmountValidation() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                -1,
                0,
                "");

        processor.process(t1);
        assertTrue(t1.is_failed());
        assertEquals("amount.not_valid", t1.get_failReason());
    }

    @Test
    public void testMaxOverdraftAmountValidation() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                0,
                -1,
                "");

        processor.process(t1);
        assertTrue(t1.is_failed());
        assertEquals("maxOverdraftAmount.not_valid", t1.get_failReason());
    }

    @Test
    public void testMetadataValidation() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                0,
                0,
                "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "01234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678912345678"
                        + "1");

        processor.process(t1);
        assertTrue(t1.is_failed());
        assertEquals("metadata.length_exceeded", t1.get_failReason());
    }

    @Test
    public void testTransactionNotAllowed() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");
        processor.process(t1);

        var t2 = new Transaction(
                1,
                1, 3,
                1, 4,
                String.format("%d:2", System.currentTimeMillis()),
                "USD",
                1,
                10,
                "");
        processor.process(t2);

        var t3 = new Transaction(
                1,
                1, 1,
                1, 3,
                String.format("%d:3", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");

        var t4 = new Transaction(
                1,
                1, 3,
                1, 4,
                String.format("%d:4", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");

        processor.process(t3, t4);
        assertTrue(t3.is_failed());
        assertEquals("transaction.not_allowed", t3.get_failReason());

        assertTrue(t4.is_failed());
        assertEquals("transaction.not_allowed", t4.get_failReason());
    }

    @Test
    public void testSourceWalletFinalBalanceArithmeticError() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                Long.MAX_VALUE,
                Long.MAX_VALUE,
                "");

        var t2 = new Transaction(
                1,
                1, 1,
                1, 3,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                Long.MAX_VALUE,
                Long.MAX_VALUE,
                "");

        assertFalse(processor.processAtomically(t1, t2));
        assertTrue(t2.is_failed());
        assertEquals("source_wallet_final_balance.arithmetic_error", t2.get_failReason());

        assertEquals(0, processor.fetchWallet(1, 1, 1).getBalance());
        assertEquals(0, processor.fetchWallet(1, 1, 2).getBalance());
        assertEquals(0, processor.fetchWallet(1, 1, 3).getBalance());
    }

    @Test
    public void testBalanceNotEnough() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                1,
                "");
        processor.process(t1);

        var t2 = new Transaction(
                1,
                1, 2,
                1, 3,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                2,
                0,
                "");

        var t3 = new Transaction(
                1,
                1, 1,
                1, 3,
                String.format("%d:3", System.currentTimeMillis()),
                "IRR",
                Long.MAX_VALUE,
                Long.MAX_VALUE,
                "");

        processor.process(t2, t3);
        assertTrue(t2.is_failed());
        assertEquals("balance.not_enough", t2.get_failReason());

        assertTrue(t3.is_failed());
        assertEquals("balance.not_enough", t3.get_failReason());
    }

    @Test
    public void testDestinationWalletFinalBalanceArithmeticError() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 3,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                Long.MAX_VALUE,
                Long.MAX_VALUE,
                "");
        processor.process(t1);

        var t2 = new Transaction(
                1,
                1, 2,
                1, 3,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                Long.MAX_VALUE,
                Long.MAX_VALUE,
                "");

        processor.process(t2);
        assertTrue(t2.is_failed());
        assertEquals("destination_wallet_final_balance.arithmetic_error", t2.get_failReason());
    }

    @Test
    public void testTransactionAlreadyExists() {
        var ts = System.currentTimeMillis();
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", ts),
                "IRR",
                1,
                10,
                "");
        processor.process(t1);

        var t2 = new Transaction(
                1,
                1, 2,
                1, 3,
                String.format("%d:1", ts),
                "IRR",
                1,
                10,
                "");

        processor.process(t2);
        assertTrue(t2.is_failed());
        assertEquals("transaction.already_exists", t2.get_failReason());
    }

    @Test
    public void testSingleItemBatch() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");
        processor.process(t1);
        assertNotNull(processor.fetchTransaction(t1.getLedger(), t1.getId()));

        var w1 = processor.fetchWallet(1, 1, 1);
        var w2 = processor.fetchWallet(1, 1, 2);
        assertEquals(-1, w1.getBalance());
        assertEquals(1, w2.getBalance());
    }

    @Test
    public void testMultipleItemsBatch() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");
        var t2 = new Transaction(
                1,
                1, 2,
                1, 3,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");
        var t3 = new Transaction(
                1,
                1, 3,
                1, 4,
                String.format("%d:3", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");
        processor.process(t1, t2, t3);
        assertNotNull(processor.fetchTransaction(t1.getLedger(), t1.getId()));
        assertNotNull(processor.fetchTransaction(t2.getLedger(), t2.getId()));
        assertNotNull(processor.fetchTransaction(t3.getLedger(), t3.getId()));

        var w1 = processor.fetchWallet(1, 1, 1);
        var w2 = processor.fetchWallet(1, 1, 2);
        var w3 = processor.fetchWallet(1, 1, 3);
        var w4 = processor.fetchWallet(1, 1, 4);
        assertEquals(-1, w1.getBalance());
        assertEquals(0, w2.getBalance());
        assertEquals(0, w3.getBalance());
        assertEquals(1, w4.getBalance());
    }

    @Test
    public void testSingleFailedInBatch() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                0,
                "");
        var t2 = new Transaction(
                1,
                1, 2,
                1, 3,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                1,
                1,
                "");
        var t3 = new Transaction(
                1,
                1, 3,
                1, 4,
                String.format("%d:3", System.currentTimeMillis()),
                "IRR",
                1,
                1,
                "");
        processor.process(t1, t2, t3);
        assertNull(processor.fetchTransaction(t1.getLedger(), t1.getId()));
        assertNotNull(processor.fetchTransaction(t2.getLedger(), t2.getId()));
        assertNotNull(processor.fetchTransaction(t3.getLedger(), t3.getId()));

        var w1 = processor.fetchWallet(1, 1, 1);
        var w2 = processor.fetchWallet(1, 1, 2);
        var w3 = processor.fetchWallet(1, 1, 3);
        var w4 = processor.fetchWallet(1, 1, 4);
        assertEquals(0, w1.getBalance());
        assertEquals(-1, w2.getBalance());
        assertEquals(0, w3.getBalance());
        assertEquals(1, w4.getBalance());
    }

    @Test
    public void testMultipleFailedInBatch() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                0,
                "");
        var t2 = new Transaction(
                1,
                1, 2,
                1, 3,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                1,
                0,
                "");
        var t3 = new Transaction(
                1,
                1, 3,
                1, 4,
                String.format("%d:3", System.currentTimeMillis()),
                "IRR",
                1,
                1,
                "");
        processor.process(t1, t2, t3);
        assertNull(processor.fetchTransaction(t1.getLedger(), t1.getId()));
        assertNull(processor.fetchTransaction(t2.getLedger(), t2.getId()));
        assertNotNull(processor.fetchTransaction(t3.getLedger(), t3.getId()));

        var w1 = processor.fetchWallet(1, 1, 1);
        var w2 = processor.fetchWallet(1, 1, 2);
        var w3 = processor.fetchWallet(1, 1, 3);
        var w4 = processor.fetchWallet(1, 1, 4);
        assertEquals(0, w1.getBalance());
        assertEquals(0, w2.getBalance());
        assertEquals(-1, w3.getBalance());
        assertEquals(1, w4.getBalance());
    }

    @Test
    public void testSingleItemAtomicBatch() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");
        assertTrue(processor.processAtomically(t1));
        assertNotNull(processor.fetchTransaction(t1.getLedger(), t1.getId()));

        var w1 = processor.fetchWallet(1, 1, 1);
        var w2 = processor.fetchWallet(1, 1, 2);
        assertEquals(-1, w1.getBalance());
        assertEquals(1, w2.getBalance());
    }

    @Test
    public void testMultipleItemsAtomicBatch() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");
        var t2 = new Transaction(
                1,
                1, 2,
                1, 3,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");
        var t3 = new Transaction(
                1,
                1, 3,
                1, 4,
                String.format("%d:3", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");
        assertTrue(processor.processAtomically(t1, t2, t3));
        assertNotNull(processor.fetchTransaction(t1.getLedger(), t1.getId()));
        assertNotNull(processor.fetchTransaction(t2.getLedger(), t2.getId()));
        assertNotNull(processor.fetchTransaction(t3.getLedger(), t3.getId()));

        var w1 = processor.fetchWallet(1, 1, 1);
        var w2 = processor.fetchWallet(1, 1, 2);
        var w3 = processor.fetchWallet(1, 1, 3);
        var w4 = processor.fetchWallet(1, 1, 4);
        assertEquals(-1, w1.getBalance());
        assertEquals(0, w2.getBalance());
        assertEquals(0, w3.getBalance());
        assertEquals(1, w4.getBalance());
    }

    @Test
    public void testSingleFailedInAtomicBatch() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                0,
                "");
        var t2 = new Transaction(
                1,
                1, 2,
                1, 3,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                1,
                1,
                "");
        var t3 = new Transaction(
                1,
                1, 3,
                1, 4,
                String.format("%d:3", System.currentTimeMillis()),
                "IRR",
                1,
                1,
                "");
        assertFalse(processor.processAtomically(t1, t2, t3));
        assertNull(processor.fetchTransaction(t1.getLedger(), t1.getId()));
        assertNull(processor.fetchTransaction(t2.getLedger(), t2.getId()));
        assertNull(processor.fetchTransaction(t3.getLedger(), t3.getId()));

        var w1 = processor.fetchWallet(1, 1, 1);
        var w2 = processor.fetchWallet(1, 1, 2);
        var w3 = processor.fetchWallet(1, 1, 3);
        assertEquals(0, w1.getBalance());
        assertEquals(0, w2.getBalance());
        assertNull(w3);
    }

    @Test
    public void testMultipleFailedInAtomicBatch() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                0,
                "");
        var t2 = new Transaction(
                1,
                1, 2,
                1, 3,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                1,
                0,
                "");
        var t3 = new Transaction(
                1,
                1, 3,
                1, 4,
                String.format("%d:3", System.currentTimeMillis()),
                "IRR",
                1,
                1,
                "");
        assertFalse(processor.processAtomically(t1, t2, t3));
        assertNull(processor.fetchTransaction(t1.getLedger(), t1.getId()));
        assertNull(processor.fetchTransaction(t2.getLedger(), t2.getId()));
        assertNull(processor.fetchTransaction(t3.getLedger(), t3.getId()));

        var w1 = processor.fetchWallet(1, 1, 1);
        var w2 = processor.fetchWallet(1, 1, 2);
        var w3 = processor.fetchWallet(1, 1, 3);
        assertEquals(0, w1.getBalance());
        assertEquals(0, w2.getBalance());
        assertNull(w3);
    }

    @Test
    public void test10MAccountsScale() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(10_000_000)
                .initialWalletsPerAccountCap(4)
                .succeededTransactionsCacheTTLSeconds(60)
                .build());

        for (int i = 1; i <= 10_000_000; i++) {
            var t = new Transaction(
                    1,
                    i, 1,
                    i, 2,
                    String.format("%d:%d-%d", System.currentTimeMillis(), 1, i),
                    "IRR",
                    1,
                    100,
                    "");

            processor.process(t);
            assertNotNull(processor.fetchTransaction(t.getLedger(), t.getId()));
        }

        for (int i = 1; i <= 10_000_000; i++) {
            var t = new Transaction(
                    1,
                    i, 3,
                    i, 4,
                    String.format("%d:%d-%d", System.currentTimeMillis(), 2, i),
                    "IRR",
                    1,
                    100,
                    "");

            processor.process(t);
            assertNotNull(processor.fetchTransaction(t.getLedger(), t.getId()));
        }
    }

    @Test
    public void testFetchAccount() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                2, 1,
                String.format("%d:t1", System.currentTimeMillis()),
                "IRR",
                1,
                100,
                "");

        processor.process(t1);

        var source = processor.fetchAccount(t1.getLedger(), t1.getSourceAccount());
        var destination = processor.fetchAccount(t1.getLedger(), t1.getDestinationAccount());
        assertNotNull(source);
        assertNotNull(destination);
        assertEquals(1, source.size());
        assertEquals(1, destination.size());

        var sourceWallet = source.stream().findAny().get();
        var destinationWallet = destination.stream().findAny().get();

        assertEquals(1, sourceWallet.getLedger());
        assertEquals(1, sourceWallet.getAccount());
        assertEquals(1, sourceWallet.getWallet());
        assertEquals("IRR", sourceWallet.getCurrency());
        assertEquals(-1, sourceWallet.getBalance());

        assertEquals(1, destinationWallet.getLedger());
        assertEquals(2, destinationWallet.getAccount());
        assertEquals(1, destinationWallet.getWallet());
        assertEquals("IRR", destinationWallet.getCurrency());
        assertEquals(1, destinationWallet.getBalance());
    }

    @Test
    public void testFetchWallet() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                2, 1,
                String.format("%d:t1", System.currentTimeMillis()),
                "IRR",
                1,
                100,
                "");

        processor.process(t1);

        var sourceWallet = processor.fetchWallet(t1.getLedger(), t1.getSourceAccount(), t1.getSourceWallet());
        var destinationWallet = processor.fetchWallet(t1.getLedger(), t1.getDestinationAccount(), t1.getDestinationWallet());
        assertNotNull(sourceWallet);
        assertNotNull(destinationWallet);

        assertEquals(1, sourceWallet.getLedger());
        assertEquals(1, sourceWallet.getAccount());
        assertEquals(1, sourceWallet.getWallet());
        assertEquals("IRR", sourceWallet.getCurrency());
        assertEquals(-1, sourceWallet.getBalance());
        assertEquals(0, sourceWallet.get_currentTurnAccumulatedAmount());

        assertEquals(1, destinationWallet.getLedger());
        assertEquals(2, destinationWallet.getAccount());
        assertEquals(1, destinationWallet.getWallet());
        assertEquals("IRR", destinationWallet.getCurrency());
        assertEquals(1, destinationWallet.getBalance());
        assertEquals(0, destinationWallet.get_currentTurnAccumulatedAmount());
    }

    @Test
    public void testFetchTransactionWithBatch() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                2, 1,
                String.format("%d:t1", System.currentTimeMillis()),
                "IRR",
                1,
                100,
                "");

        processor.process(t1);

        var transaction = processor.fetchTransaction(t1.getLedger(), t1.getId());
        assertNotNull(transaction);

        assertEquals(1, transaction.getLedger());
        assertEquals(1, transaction.getSourceAccount());
        assertEquals(1, transaction.getSourceWallet());
        assertEquals(2, transaction.getDestinationAccount());
        assertEquals(1, transaction.getDestinationWallet());
        assertEquals(t1.getId(), transaction.getId());
        assertEquals("IRR", transaction.getCurrency());
        assertEquals(1, transaction.getAmount());
        assertEquals(100, transaction.getMaxOverdraftAmount());
        assertEquals(-1, transaction.getSourceWalletNewBalance());
        assertEquals(1, transaction.getDestinationWalletNewBalance());
        assertTrue(System.currentTimeMillis() >= transaction.getTs());
        assertFalse(transaction.is_failed());
        assertNull(transaction.get_failReason());
        assertNotNull(transaction.get_sourceWallet());
        assertNotNull(transaction.get_destinationWallet());
    }

    @Test
    public void testFetchTransactionWithAtomicBatch() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                2, 1,
                String.format("%d:t1", System.currentTimeMillis()),
                "IRR",
                1,
                100,
                "");

        processor.processAtomically(t1);

        var transaction = processor.fetchTransaction(t1.getLedger(), t1.getId());
        assertNotNull(transaction);

        assertEquals(1, transaction.getLedger());
        assertEquals(1, transaction.getSourceAccount());
        assertEquals(1, transaction.getSourceWallet());
        assertEquals(2, transaction.getDestinationAccount());
        assertEquals(1, transaction.getDestinationWallet());
        assertEquals(t1.getId(), transaction.getId());
        assertEquals("IRR", transaction.getCurrency());
        assertEquals(1, transaction.getAmount());
        assertEquals(100, transaction.getMaxOverdraftAmount());
        assertEquals(-1, transaction.getSourceWalletNewBalance());
        assertEquals(1, transaction.getDestinationWalletNewBalance());
        assertTrue(System.currentTimeMillis() >= transaction.getTs());
        assertFalse(transaction.is_failed());
        assertNull(transaction.get_failReason());
        assertNotNull(transaction.get_sourceWallet());
        assertNotNull(transaction.get_destinationWallet());
    }

    @Test
    public void testReverseBalancesOfSucceededTransactions() {
        var processor = Processor.newInstance(new LedgerConfig.Builder()
                .initialAccountsCap(1)
                .initialWalletsPerAccountCap(2)
                .succeededTransactionsCacheTTLSeconds(10)
                .build());

        var t1 = new Transaction(
                1,
                1, 1,
                1, 2,
                String.format("%d:1", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");
        var t2 = new Transaction(
                1,
                1, 2,
                1, 3,
                String.format("%d:2", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");
        var t3 = new Transaction(
                1,
                1, 3,
                1, 4,
                String.format("%d:3", System.currentTimeMillis()),
                "IRR",
                1,
                10,
                "");
        assertTrue(processor.processAtomically(t1, t2, t3));
        processor.reverseBalancesOfSucceededTransactions(t1, t2, t3);

        assertNull(processor.fetchTransaction(t1.getLedger(), t1.getId()));
        assertNull(processor.fetchTransaction(t2.getLedger(), t2.getId()));
        assertNull(processor.fetchTransaction(t3.getLedger(), t3.getId()));

        var w1 = processor.fetchWallet(1, 1, 1);
        var w2 = processor.fetchWallet(1, 1, 2);
        var w3 = processor.fetchWallet(1, 1, 3);
        var w4 = processor.fetchWallet(1, 1, 4);
        assertEquals(0, w1.getBalance());
        assertEquals(0, w2.getBalance());
        assertEquals(0, w3.getBalance());
        assertEquals(0, w4.getBalance());
    }
}
