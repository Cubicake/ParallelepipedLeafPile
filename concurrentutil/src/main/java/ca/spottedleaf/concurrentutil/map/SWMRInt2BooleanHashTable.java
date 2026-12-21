package ca.spottedleaf.concurrentutil.map;

import ca.spottedleaf.common.function.BiIntBooleanConsumer;
import ca.spottedleaf.concurrentutil.util.ConcurrentUtil;
import ca.spottedleaf.common.util.HashUtil;
import ca.spottedleaf.common.util.IntegerUtil;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;

import java.lang.invoke.VarHandle;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

// trimmed down version of SWMRHashTable
public class SWMRInt2BooleanHashTable {

    protected int size;

    protected TableEntry[] table;

    protected final float loadFactor;

    protected static final VarHandle SIZE_HANDLE = ConcurrentUtil.getVarHandle(SWMRInt2BooleanHashTable.class, "size", int.class);
    protected static final VarHandle TABLE_HANDLE = ConcurrentUtil.getVarHandle(SWMRInt2BooleanHashTable.class, "table", TableEntry[].class);

    /* size */

    protected final int getSizePlain() {
        return (int)SIZE_HANDLE.get(this);
    }

    protected final int getSizeOpaque() {
        return (int)SIZE_HANDLE.getOpaque(this);
    }

    protected final int getSizeAcquire() {
        return (int)SIZE_HANDLE.getAcquire(this);
    }

    protected final void setSizePlain(final int value) {
        SIZE_HANDLE.set(this, value);
    }

    protected final void setSizeOpaque(final int value) {
        SIZE_HANDLE.setOpaque(this, value);
    }

    protected final void setSizeRelease(final int value) {
        SIZE_HANDLE.setRelease(this, value);
    }

    /* table */

    protected final TableEntry[] getTablePlain() {
        return (TableEntry[])TABLE_HANDLE.get(this);
    }

    protected final TableEntry[] getTableAcquire() {
        return (TableEntry[])TABLE_HANDLE.getAcquire(this);
    }

    protected final void setTablePlain(final TableEntry[] table) {
        TABLE_HANDLE.set(this, table);
    }

    protected final void setTableRelease(final TableEntry[] table) {
        TABLE_HANDLE.setRelease(this, table);
    }

    protected static final int DEFAULT_CAPACITY = 16;
    protected static final float DEFAULT_LOAD_FACTOR = 0.75f;
    protected static final int MAXIMUM_CAPACITY = Integer.MIN_VALUE >>> 1;

    /**
     * Constructs this map with a capacity of {@code 16} and load factor of {@code 0.75f}.
     */
    public SWMRInt2BooleanHashTable() {
        this(DEFAULT_CAPACITY, DEFAULT_LOAD_FACTOR);
    }

    /**
     * Constructs this map with the specified capacity and load factor of {@code 0.75f}.
     * @param capacity specified initial capacity, > 0
     */
    public SWMRInt2BooleanHashTable(final int capacity) {
        this(capacity, DEFAULT_LOAD_FACTOR);
    }

    /**
     * Constructs this map with the specified capacity and load factor.
     * @param capacity specified capacity, > 0
     * @param loadFactor specified load factor, {@code > 0 && finite}
     */
    public SWMRInt2BooleanHashTable(final int capacity, final float loadFactor) {
        final int tableSize = getCapacityFor(capacity);

        if (loadFactor <= 0.0 || !Float.isFinite(loadFactor)) {
            throw new IllegalArgumentException("Invalid load factor: " + loadFactor);
        }

        final TableEntry[] table = new TableEntry[tableSize];
        this.setTablePlain(table);

        if (tableSize == MAXIMUM_CAPACITY) {
            this.threshold = -1;
        } else {
            this.threshold = getTargetCapacity(tableSize, loadFactor);
        }

        this.loadFactor = loadFactor;
    }

    /**
     * Constructs this map with a capacity of {@code 16} or the specified map's size, whichever is larger, and
     * with a load factor of {@code 0.75f}.
     * All of the specified map's entries are copied into this map.
     * @param other The specified map.
     */
    public SWMRInt2BooleanHashTable(final SWMRInt2BooleanHashTable other) {
        this(DEFAULT_CAPACITY, DEFAULT_LOAD_FACTOR, other);
    }

    /**
     * Constructs this map with a minimum capacity of the specified capacity or the specified map's size, whichever is larger, and
     * with a load factor of {@code 0.75f}.
     * All of the specified map's entries are copied into this map.
     * @param capacity specified capacity, > 0
     * @param other The specified map.
     */
    public SWMRInt2BooleanHashTable(final int capacity, final SWMRInt2BooleanHashTable other) {
        this(capacity, DEFAULT_LOAD_FACTOR, other);
    }

    /**
     * Constructs this map with a min capacity of the specified capacity or the specified map's size, whichever is larger, and
     * with the specified load factor.
     * All of the specified map's entries are copied into this map.
     * @param capacity specified capacity, > 0
     * @param loadFactor specified load factor, {@code > 0 && finite}
     * @param other The specified map.
     */
    public SWMRInt2BooleanHashTable(final int capacity, final float loadFactor, final SWMRInt2BooleanHashTable other) {
        this(Math.max(Objects.requireNonNull(other, "Null map").size(), capacity), loadFactor);
        this.putAll(other);
    }

    protected static TableEntry getAtIndexOpaque(final TableEntry[] table, final int index) {
        return (TableEntry)TableEntry.TABLE_ENTRY_ARRAY_HANDLE.getOpaque(table, index);
    }

    protected static void setAtIndexRelease(final TableEntry[] table, final int index, final TableEntry value) {
        TableEntry.TABLE_ENTRY_ARRAY_HANDLE.setRelease(table, index, value);
    }

    public final float getLoadFactor() {
        return this.loadFactor;
    }

    protected static int getCapacityFor(final int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Invalid capacity: " + capacity);
        }
        if (capacity >= MAXIMUM_CAPACITY) {
            return MAXIMUM_CAPACITY;
        }
        return IntegerUtil.roundCeilLog2(capacity);
    }

    /** Callers must still use acquire when reading the value of the entry. */
    protected final TableEntry getEntryForOpaque(final int key) {
        final int hash = SWMRInt2BooleanHashTable.getHash(key);
        final TableEntry[] table = this.getTableAcquire();

        for (TableEntry curr = getAtIndexOpaque(table, hash & (table.length - 1)); curr != null; curr = curr.getNextOpaque()) {
            if (key == curr.key) {
                return curr;
            }
        }

        return null;
    }

    protected final TableEntry getEntryForPlain(final int key) {
        final int hash = SWMRInt2BooleanHashTable.getHash(key);
        final TableEntry[] table = this.getTablePlain();

        for (TableEntry curr = table[hash & (table.length - 1)]; curr != null; curr = curr.getNextPlain()) {
            if (key == curr.key) {
                return curr;
            }
        }

        return null;
    }

    /* MT-Safe */

    /** must be deterministic given a key */
    protected static int getHash(final int key) {
        return HashUtil.mix(key);
    }

    // rets -1 if capacity*loadFactor is too large
    protected static int getTargetCapacity(final int capacity, final float loadFactor) {
        final double ret = (double)capacity * (double)loadFactor;
        if (Double.isInfinite(ret) || ret >= ((double)Integer.MAX_VALUE)) {
            return -1;
        }

        return (int)ret;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        /* Make no attempt to deal with concurrent modifications */
        if (!(obj instanceof SWMRInt2BooleanHashTable other)) {
            return false;
        }

        if (this.size() != other.size()) {
            return false;
        }

        final TableEntry[] table = this.getTableAcquire();

        for (int i = 0, len = table.length; i < len; ++i) {
            for (TableEntry curr = getAtIndexOpaque(table, i); curr != null; curr = curr.getNextOpaque()) {
                if (!other.contains(curr.key, curr.getValueAcquire())) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        /* Make no attempt to deal with concurrent modifications */
        int hash = 0;
        final TableEntry[] table = this.getTableAcquire();

        for (int i = 0, len = table.length; i < len; ++i) {
            for (TableEntry curr = getAtIndexOpaque(table, i); curr != null; curr = curr.getNextOpaque()) {
                hash += curr.hashCode();
            }
        }

        return hash;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        final StringBuilder builder = new StringBuilder(64);
        builder.append("SingleWriterMultiReaderHashMap:{");

        this.forEach((final int key, final boolean value) -> {
            builder.append("{key: \"").append(key).append("\", value: \"").append(value).append("\"}");
        });

        return builder.append('}').toString();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SWMRInt2BooleanHashTable clone() {
        return new SWMRInt2BooleanHashTable(this.getTableAcquire().length, this.loadFactor, this);
    }

    /**
     * {@inheritDoc}
     */
    public void forEach(final Consumer<? super TableEntry> action) {
        Objects.requireNonNull(action, "Null action");

        final TableEntry[] table = this.getTableAcquire();
        for (int i = 0, len = table.length; i < len; ++i) {
            for (TableEntry curr = getAtIndexOpaque(table, i); curr != null; curr = curr.getNextOpaque()) {
                action.accept(curr);
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    public void forEach(final BiIntBooleanConsumer action) {
        Objects.requireNonNull(action, "Null action");

        final TableEntry[] table = this.getTableAcquire();
        for (int i = 0, len = table.length; i < len; ++i) {
            for (TableEntry curr = getAtIndexOpaque(table, i); curr != null; curr = curr.getNextOpaque()) {
                final boolean value = curr.getValueAcquire();

                action.accept(curr.key, value);
            }
        }
    }

    /**
     * Provides the specified consumer with all keys contained within this map.
     * @param action The specified consumer.
     */
    public void forEachKey(final IntConsumer action) {
        Objects.requireNonNull(action, "Null action");

        final TableEntry[] table = this.getTableAcquire();
        for (int i = 0, len = table.length; i < len; ++i) {
            for (TableEntry curr = getAtIndexOpaque(table, i); curr != null; curr = curr.getNextOpaque()) {
                action.accept(curr.key);
            }
        }
    }

    /**
     * Provides the specified consumer with all values contained within this map. Equivalent to {@code map.values().forEach(Consumer)}.
     * @param action The specified consumer.
     */
    public void forEachValue(final BooleanConsumer action) {
        Objects.requireNonNull(action, "Null action");

        final TableEntry[] table = this.getTableAcquire();
        for (int i = 0, len = table.length; i < len; ++i) {
            for (TableEntry curr = getAtIndexOpaque(table, i); curr != null; curr = curr.getNextOpaque()) {
                final boolean value = curr.getValueAcquire();

                action.accept(value);
            }
        }
    }

    /**
     * Returns the value mapped to {@code key}, or {@code false} if no such mapping exists.
     * Use {@link #containsKey(int)} when {@code false} and absent must be distinguished.
     */
    public boolean get(final int key) {
        final TableEntry entry = this.getEntryForOpaque(key);
        return entry != null && entry.getValueAcquire();
    }

    /**
     * {@inheritDoc}
     */
    public boolean containsKey(final int key) {
        final TableEntry entry = this.getEntryForOpaque(key);
        if (entry == null) {
            return false;
        }

        // Preserve the acquire read-ordering behavior even when the stored value is false.
        entry.getValueAcquire();
        return true;
    }

    /**
     * Returns {@code true} if this map contains an entry with the specified key and value at some point during this call.
     * @param key The specified key.
     * @param value The specified value.
     * @return {@code true} if this map contains an entry with the specified key and value.
     */
    public boolean contains(final int key, final boolean value) {
        final TableEntry entry = this.getEntryForOpaque(key);
        return entry != null && entry.getValueAcquire() == value;
    }

    /**
     * {@inheritDoc}
     */
    public boolean getOrDefault(final int key, final boolean defaultValue) {
        final TableEntry entry = this.getEntryForOpaque(key);

        return entry == null ? defaultValue : entry.getValueAcquire();
    }

    /**
     * {@inheritDoc}
     */
    public int size() {
        return this.getSizeAcquire();
    }

    /**
     * {@inheritDoc}
     */
    public boolean isEmpty() {
        return this.getSizeAcquire() == 0;
    }

    /* Non-MT-Safe */

    protected int threshold;

    protected final void checkResize(final int minCapacity) {
        if (minCapacity <= this.threshold || this.threshold < 0) {
            return;
        }

        final TableEntry[] table = this.getTablePlain();
        int newCapacity = minCapacity >= MAXIMUM_CAPACITY ? MAXIMUM_CAPACITY : IntegerUtil.roundCeilLog2(minCapacity);
        if (newCapacity < 0) {
            newCapacity = MAXIMUM_CAPACITY;
        }
        if (newCapacity <= table.length) {
            if (newCapacity == MAXIMUM_CAPACITY) {
                return;
            }
            newCapacity = table.length << 1;
        }

        final TableEntry[] newTable = new TableEntry[newCapacity];
        final int indexMask = newCapacity - 1;

        for (int i = 0, len = table.length; i < len; ++i) {
            for (TableEntry entry = table[i]; entry != null; entry = entry.getNextPlain()) {
                final int key = entry.key;
                final int hash = SWMRInt2BooleanHashTable.getHash(key);
                final int index = hash & indexMask;

                /* we need to create a new entry since there could be reading threads */
                final TableEntry insert = new TableEntry(key, entry.getValuePlain());

                final TableEntry prev = newTable[index];

                newTable[index] = insert;
                insert.setNextPlain(prev);
            }
        }

        if (newCapacity == MAXIMUM_CAPACITY) {
            this.threshold = -1; /* No more resizing */
        } else {
            this.threshold = getTargetCapacity(newCapacity, this.loadFactor);
        }
        this.setTableRelease(newTable); /* use release to publish entries in table */
    }

    protected final int addToSize(final int num) {
        final int newSize = this.getSizePlain() + num;

        this.setSizeOpaque(newSize);
        this.checkResize(newSize);

        return newSize;
    }

    protected final int removeFromSize(final int num) {
        final int newSize = this.getSizePlain() - num;

        this.setSizeOpaque(newSize);

        return newSize;
    }

    protected final boolean put(final int key, final boolean value, final boolean onlyIfAbsent) {
        final TableEntry[] table = this.getTablePlain();
        final int hash = SWMRInt2BooleanHashTable.getHash(key);
        final int index = hash & (table.length - 1);

        final TableEntry head = table[index];
        if (head == null) {
            final TableEntry insert = new TableEntry(key, value);
            setAtIndexRelease(table, index, insert);
            this.addToSize(1);
            return false;
        }

        for (TableEntry curr = head;;) {
            if (key == curr.key) {
                final boolean currVal = curr.getValuePlain();
                if (!onlyIfAbsent) {
                    curr.setValueRelease(value);
                }
                return currVal;
            }

            final TableEntry next = curr.getNextPlain();
            if (next != null) {
                curr = next;
                continue;
            }

            final TableEntry insert = new TableEntry(key, value);

            curr.setNextRelease(insert);
            this.addToSize(1);
            return false;
        }
    }

    /**
     * Returns the previous value mapped to {@code key}, or {@code false} if no such mapping existed.
     * Use {@link #containsKey(int)} before this call when {@code false} and absent must be distinguished.
     */
    public boolean put(final int key, final boolean value) {
        return this.put(key, value, false);
    }

    /**
     * Returns the existing value mapped to {@code key}, or {@code false} if the mapping was inserted.
     * Use {@link #containsKey(int)} before this call when {@code false} and absent must be distinguished.
     */
    public boolean putIfAbsent(final int key, final boolean value) {
        return this.put(key, value, true);
    }

    protected final boolean removeEntry(final int key, final int hash) {
        final TableEntry[] table = this.getTablePlain();
        final int index = (table.length - 1) & hash;

        final TableEntry head = table[index];
        if (head == null) {
            return false;
        }

        if (head.key == key) {
            setAtIndexRelease(table, index, head.getNextPlain());
            this.removeFromSize(1);

            return true;
        }

        for (TableEntry curr = head.getNextPlain(), prev = head; curr != null; prev = curr, curr = curr.getNextPlain()) {
            if (key == curr.key) {
                prev.setNextRelease(curr.getNextPlain());
                this.removeFromSize(1);

                return true;
            }
        }

        return false;
    }

    protected final boolean removeEntry(final int key, final int hash, final boolean expect) {
        final TableEntry[] table = this.getTablePlain();
        final int index = (table.length - 1) & hash;

        final TableEntry head = table[index];
        if (head == null) {
            return false;
        }

        if (head.key == key) {
            if (head.value == expect) {
                setAtIndexRelease(table, index, head.getNextPlain());
                this.removeFromSize(1);

                return true;
            } else {
                return false;
            }
        }

        for (TableEntry curr = head.getNextPlain(), prev = head; curr != null; prev = curr, curr = curr.getNextPlain()) {
            if (key == curr.key) {
                if (curr.value == expect) {
                    prev.setNextRelease(curr.getNextPlain());
                    this.removeFromSize(1);

                    return true;
                } else {
                    return false;
                }
            }
        }

        return false;
    }

    /**
     * Removes the entry mapped to {@code key}.
     * @return {@code true} if an entry was removed.
     */
    public boolean remove(final int key) {
        return this.removeEntry(key, SWMRInt2BooleanHashTable.getHash(key));
    }

    /**
     * Removes the entry mapped to {@code key} only if it currently maps to {@code expect}.
     * @return {@code true} if an entry was removed.
     */
    public boolean remove(final int key, final boolean expect) {
        return this.removeEntry(key, SWMRInt2BooleanHashTable.getHash(key), expect);
    }

    /**
     * {@inheritDoc}
     */
    public void putAll(final SWMRInt2BooleanHashTable map) {
        Objects.requireNonNull(map, "Null map");

        final int size = map.size();
        this.checkResize(Math.max(this.getSizePlain() + size/2, size)); /* preemptively resize */
        map.forEach(this::put);
    }

    /**
     * {@inheritDoc}
     * <p>
     * This call is non-atomic and the order that which entries are removed is undefined. The clear operation itself
     * is release ordered, that is, after the clear operation is performed a release fence is performed.
     * </p>
     */
    public void clear() {
        Arrays.fill(this.getTablePlain(), null);
        this.setSizeRelease(0);
    }

    public static final class TableEntry {

        private static final VarHandle TABLE_ENTRY_ARRAY_HANDLE = ConcurrentUtil.getArrayHandle(TableEntry[].class);

        private final int key;
        private boolean value;

        private TableEntry next;

        private static final VarHandle VALUE_HANDLE = ConcurrentUtil.getVarHandle(TableEntry.class, "value", boolean.class);
        private static final VarHandle NEXT_HANDLE = ConcurrentUtil.getVarHandle(TableEntry.class, "next", TableEntry.class);

        /* value */

        private boolean getValuePlain() {
            return (boolean)VALUE_HANDLE.get(this);
        }

        private boolean getValueAcquire() {
            return (boolean)VALUE_HANDLE.getAcquire(this);
        }

        private void setValueRelease(final boolean to) {
            VALUE_HANDLE.setRelease(this, to);
        }

        /* next */

        private TableEntry getNextPlain() {
            return (TableEntry)NEXT_HANDLE.get(this);
        }

        private TableEntry getNextOpaque() {
            return (TableEntry)NEXT_HANDLE.getOpaque(this);
        }

        private void setNextPlain(final TableEntry next) {
            NEXT_HANDLE.set(this, next);
        }

        private void setNextRelease(final TableEntry next) {
            NEXT_HANDLE.setRelease(this, next);
        }

        private TableEntry(final int key, final boolean value) {
            this.key = key;
            this.value = value;
        }

        public int getKey() {
            return this.key;
        }

        public boolean getValue() {
            return this.getValueAcquire();
        }

        @Override
        public int hashCode() {
            return Integer.hashCode(this.key) ^ Boolean.hashCode(this.getValueAcquire());
        }
    }
}
