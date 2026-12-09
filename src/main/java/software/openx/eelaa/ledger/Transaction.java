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

import io.netty.buffer.ByteBuf;
import software.openx.eelaa.protocol.V1BinaryFrameDeserializable;
import software.openx.eelaa.protocol.V1BinaryFrameSerializable;
import software.openx.eelaa.util.StringUtil;

import java.lang.foreign.MemorySegment;
import java.util.concurrent.atomic.AtomicLong;

import static java.nio.charset.StandardCharsets.UTF_8;
import static software.openx.eelaa.ledger.LedgerConfig.TRANSACTION_ID_REQUIRED_BACKOFF_MS;
import static software.openx.eelaa.util.ByteBufUtil.readNullTerminatedUTF8String;
import static software.openx.eelaa.util.MemorySegmentUtil.*;

/**
 * @author Alireza Pourtaghi
 */
public final class Transaction implements V1BinaryFrameSerializable, V1BinaryFrameDeserializable<Transaction> {
    public static final Transaction DESERIALIZER = new Transaction(0, "");

    private final int ledger;
    private final long sourceAccount;
    private final int sourceWallet;
    private final long destinationAccount;
    private final int destinationWallet;
    private final String id;
    private final String currency;
    private final long amount;
    private final long maxOverdraftAmount;
    private final String metadata;
    private long sourceWalletNewBalance;
    private long destinationWalletNewBalance;
    private long ts;
    private boolean _failed;
    private String _failReason;
    private Wallet _sourceWallet;
    private Wallet _destinationWallet;
    private MemorySegment _memoryPointer;
    private boolean _addedToCacheCurrentTurn;

    Transaction(final int ledger, final String id) {
        this(ledger, 0, 0, 0, 0, id, "", 0, 0, "");
    }

    public Transaction(final int ledger, final long sourceAccount, final int sourceWallet,
                       final long destinationAccount, final int destinationWallet, final String id,
                       final String currency, final long amount, final long maxOverdraftAmount, final String metadata) {

        this.ledger = ledger;
        this.sourceAccount = sourceAccount;
        this.sourceWallet = sourceWallet;
        this.destinationAccount = destinationAccount;
        this.destinationWallet = destinationWallet;
        this.id = id == null ? "" : id;
        this.currency = currency == null ? "" : currency;
        this.amount = amount;
        this.maxOverdraftAmount = maxOverdraftAmount;
        this.metadata = metadata == null ? "" : metadata;
        this.sourceWalletNewBalance = 0;
        this.destinationWalletNewBalance = 0;
        this.ts = 0;
        this._failed = false;
        this._failReason = null;
        this._sourceWallet = null;
        this._destinationWallet = null;
        this._memoryPointer = null;
        this._addedToCacheCurrentTurn = false;
    }

    private Transaction(final int ledger, final long sourceAccount, final int sourceWallet,
                        final long destinationAccount, final int destinationWallet, final String id,
                        final String currency, final long amount, final long maxOverdraftAmount, final String metadata,
                        final long sourceWalletNewBalance, final long destinationWalletNewBalance, final long ts) {

        this.ledger = ledger;
        this.sourceAccount = sourceAccount;
        this.sourceWallet = sourceWallet;
        this.destinationAccount = destinationAccount;
        this.destinationWallet = destinationWallet;
        this.id = id == null ? "" : id;
        this.currency = currency == null ? "" : currency;
        this.amount = amount;
        this.maxOverdraftAmount = maxOverdraftAmount;
        this.metadata = metadata == null ? "" : metadata;
        this.sourceWalletNewBalance = sourceWalletNewBalance;
        this.destinationWalletNewBalance = destinationWalletNewBalance;
        this.ts = ts;
    }

    @Override
    public int dataLength() {
        var length = Math.addExact(68, StringUtil.requiredNullTerminatedUTF8BytesLength(id));
        length = Math.addExact(length, StringUtil.requiredNullTerminatedUTF8BytesLength(currency));
        length = Math.addExact(length, StringUtil.requiredNullTerminatedUTF8BytesLength(metadata));

        return length;
    }

    @Override
    public void serialize(final MemorySegment memory, long position) {
        position = putIntLE(memory, position, getLedger());
        position = putLongLE(memory, position, getSourceAccount());
        position = putIntLE(memory, position, getSourceWallet());
        position = putLongLE(memory, position, getDestinationAccount());
        position = putIntLE(memory, position, getDestinationWallet());
        position = putString(memory, position, getId());
        position = putString(memory, position, getCurrency());
        position = putLongLE(memory, position, getAmount());
        position = putLongLE(memory, position, getMaxOverdraftAmount());
        position = putString(memory, position, getMetadata());
        position = putLongLE(memory, position, getSourceWalletNewBalance());
        position = putLongLE(memory, position, getDestinationWalletNewBalance());
        putLongLE(memory, position, getTs());
    }

    @Override
    public void serialize(final ByteBuf buffer) {
        buffer.writeInt(getLedger());
        buffer.writeLong(getSourceAccount());
        buffer.writeInt(getSourceWallet());
        buffer.writeLong(getDestinationAccount());
        buffer.writeInt(getDestinationWallet());
        buffer.writeCharSequence(getId(), UTF_8);
        buffer.writeZero(1);
        buffer.writeCharSequence(getCurrency(), UTF_8);
        buffer.writeZero(1);
        buffer.writeLong(getAmount());
        buffer.writeLong(getMaxOverdraftAmount());
        buffer.writeCharSequence(getMetadata(), UTF_8);
        buffer.writeZero(1);
        buffer.writeLong(getSourceWalletNewBalance());
        buffer.writeLong(getDestinationWalletNewBalance());
        buffer.writeLong(getTs());
    }

    @Override
    public Transaction deserialize(final MemorySegment serialized, final AtomicLong position, final byte version,
                                   final byte flags, final int dataLength) {

        return new Transaction(
                getIntLE(serialized, position),
                getLongLE(serialized, position),
                getIntLE(serialized, position),
                getLongLE(serialized, position),
                getIntLE(serialized, position),
                getString(serialized, position),
                getString(serialized, position),
                getLongLE(serialized, position),
                getLongLE(serialized, position),
                getString(serialized, position),
                getLongLE(serialized, position),
                getLongLE(serialized, position),
                getLongLE(serialized, position));
    }

    @Override
    public Transaction deserialize(final ByteBuf serialized, final byte version, final byte flags,
                                   final int dataLength) {

        return new Transaction(
                serialized.readInt(),
                serialized.readLong(),
                serialized.readInt(),
                serialized.readLong(),
                serialized.readInt(),
                readNullTerminatedUTF8String(serialized),
                readNullTerminatedUTF8String(serialized),
                serialized.readLong(),
                serialized.readLong(),
                readNullTerminatedUTF8String(serialized),
                serialized.readLong(),
                serialized.readLong(),
                serialized.readLong());
    }

    public String validate(final long now) {
        // First check id existence.
        if (id.isBlank() || id.length() > 128) {
            return "id.not_valid";
        }

        if (ledger <= 0) {
            return "ledger.not_valid";
        }

        if (sourceAccount <= 0) {
            return "sourceAccount.not_valid";
        }

        if (sourceWallet == 0) {
            return "sourceWallet.not_valid";
        }

        if (destinationAccount <= 0) {
            return "destinationAccount.not_valid";
        }

        if (destinationWallet == 0) {
            return "destinationWallet.not_valid";
        }

        if (sourceAccount == destinationAccount && sourceWallet == destinationWallet) {
            return "transaction.not_valid";
        }

        try {
            final var ts = Long.parseLong(id.split(":")[0]);
            if (ts < now - TRANSACTION_ID_REQUIRED_BACKOFF_MS || ts > now) {
                return "id.ts_part_not_valid";
            }
        } catch (final IndexOutOfBoundsException ex) {
            return "id.not_valid";
        } catch (final NumberFormatException ex) {
            return "id.ts_part_not_valid";
        }

        if (currency.isBlank() || currency.length() > 32) {
            return "currency.not_valid";
        }

        if (amount < 0) {
            return "amount.not_valid";
        }

        if (maxOverdraftAmount < 0) {
            return "maxOverdraftAmount.not_valid";
        }

        if (metadata.length() > 2048) {
            return "metadata.length_exceeded";
        }

        return null;
    }

    public int getLedger() {
        return ledger;
    }

    public long getSourceAccount() {
        return sourceAccount;
    }

    public int getSourceWallet() {
        return sourceWallet;
    }

    public long getDestinationAccount() {
        return destinationAccount;
    }

    public int getDestinationWallet() {
        return destinationWallet;
    }

    public String getId() {
        return id;
    }

    public String getCurrency() {
        return currency;
    }

    public long getAmount() {
        return amount;
    }

    public long getMaxOverdraftAmount() {
        return maxOverdraftAmount;
    }

    public String getMetadata() {
        return metadata;
    }

    public long getSourceWalletNewBalance() {
        return sourceWalletNewBalance;
    }

    public long getDestinationWalletNewBalance() {
        return destinationWalletNewBalance;
    }

    public long getTs() {
        return ts;
    }

    public boolean is_failed() {
        return _failed;
    }

    public String get_failReason() {
        return _failReason;
    }

    public Wallet get_sourceWallet() {
        return _sourceWallet;
    }

    public Wallet get_destinationWallet() {
        return _destinationWallet;
    }

    public MemorySegment get_memoryPointer() {
        return _memoryPointer;
    }

    public boolean is_addedToCacheCurrentTurn() {
        return _addedToCacheCurrentTurn;
    }

    public void setSourceWalletNewBalance(final long sourceWalletNewBalance) {
        this.sourceWalletNewBalance = sourceWalletNewBalance;
    }

    public void setDestinationWalletNewBalance(final long destinationWalletNewBalance) {
        this.destinationWalletNewBalance = destinationWalletNewBalance;
    }

    public void setTs(final long ts) {
        this.ts = ts;
    }

    public void set_failed(final boolean _failed) {
        this._failed = _failed;
    }

    public void set_failReason(final String _failReason) {
        this._failReason = _failReason;
    }

    public void set_sourceWallet(final Wallet _sourceWallet) {
        this._sourceWallet = _sourceWallet;
    }

    public void set_destinationWallet(final Wallet _destinationWallet) {
        this._destinationWallet = _destinationWallet;
    }

    public void set_memoryPointer(final MemorySegment _memoryPointer) {
        this._memoryPointer = _memoryPointer;
    }

    public void set_addedToCacheCurrentTurn(boolean _addedToCacheCurrentTurn) {
        this._addedToCacheCurrentTurn = _addedToCacheCurrentTurn;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Transaction transaction)) return false;

        return getLedger() == transaction.getLedger() &&
                getId().equals(transaction.getId());
    }

    @Override
    public int hashCode() {
        int result = getLedger();
        result = 31 * result + getId().hashCode();
        return result;
    }

    @Override
    public String toString() {
        return "Transaction{" +
                "ledger=" + ledger +
                ", sourceAccount=" + sourceAccount +
                ", sourceWallet=" + sourceWallet +
                ", destinationAccount=" + destinationAccount +
                ", destinationWallet=" + destinationWallet +
                ", id='" + id + '\'' +
                ", currency='" + currency + '\'' +
                ", amount=" + amount +
                ", maxOverdraftAmount=" + maxOverdraftAmount +
                ", metadata='" + metadata + '\'' +
                ", sourceWalletNewBalance=" + sourceWalletNewBalance +
                ", destinationWalletNewBalance=" + destinationWalletNewBalance +
                ", ts=" + ts +
                ", _failed=" + _failed +
                ", _failReason='" + _failReason + '\'' +
                ", _sourceWallet=" + _sourceWallet +
                ", _destinationWallet=" + _destinationWallet +
                ", _memoryPointer=" + _memoryPointer +
                ", _addedToCacheCurrentTurn=" + _addedToCacheCurrentTurn +
                '}';
    }
}
