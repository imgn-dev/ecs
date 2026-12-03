package be.imgn.ecs.internal;

import java.util.Arrays;
import java.util.NoSuchElementException;

/// A map from non-negative `int` keys to `int` values that neither boxes nor allocates, except when it grows.
///
/// Open addressing with linear probing, a power-of-two capacity and a load factor of 0.5. Keys are component ids,
/// never negative, so `-1` marks an empty slot.
public final class IntIntMap {

    private static final int EMPTY = -1;
    private static final int INITIAL_CAPACITY = 8;
    // 2^32 divided by the golden ratio: multiplying by it spreads consecutive keys over the table.
    private static final int GOLDEN = 0x9E3779B9;

    private int[] keys;
    private int[] values;
    private int size;

    /// Creates an empty map.
    public IntIntMap() {
        keys = new int[INITIAL_CAPACITY];
        Arrays.fill(keys, EMPTY);
        values = new int[INITIAL_CAPACITY];
    }

    /// Returns the value of a key.
    ///
    /// @param key the key, not negative
    /// @return its value
    /// @throws NoSuchElementException if the map has no such key
    public int get(int key) {
        var slot = slot(keys, key);
        if (keys[slot] == EMPTY) {
            throw new NoSuchElementException("No key " + key);
        }
        return values[slot];
    }

    /// Returns the value of a key, or a default value if the map has no such key.
    ///
    /// @param key the key, not negative
    /// @param defaultValue the value returned for a missing key
    /// @return its value, or `defaultValue`
    public int getOrDefault(int key, int defaultValue) {
        var slot = slot(keys, key);
        return keys[slot] == EMPTY ? defaultValue : values[slot];
    }

    /// Sets the value of a key.
    ///
    /// @param key the key, not negative
    /// @param value its value
    public void put(int key, int value) {
        var slot = slot(keys, key);
        if (keys[slot] == EMPTY) {
            if (2 * (size + 1) > keys.length) {
                grow();
                slot = slot(keys, key);
            }
            keys[slot] = key;
            size++;
        }
        values[slot] = value;
    }

    /// Returns the number of keys.
    ///
    /// @return the number of keys
    public int size() {
        return size;
    }

    private void grow() {
        var oldKeys = keys;
        var oldValues = values;
        keys = new int[oldKeys.length * 2];
        Arrays.fill(keys, EMPTY);
        values = new int[oldKeys.length * 2];
        for (var i = 0; i < oldKeys.length; i++) {
            if (oldKeys[i] != EMPTY) {
                var slot = slot(keys, oldKeys[i]);
                keys[slot] = oldKeys[i];
                values[slot] = oldValues[i];
            }
        }
    }

    // The slot holding the key, or the empty slot where it belongs; the load factor guarantees an empty slot.
    private static int slot(int[] keys, int key) {
        var mask = keys.length - 1;
        var slot = mix(key) & mask;
        while (keys[slot] != EMPTY && keys[slot] != key) {
            slot = (slot + 1) & mask;
        }
        return slot;
    }

    // Component ids are small and dense; spreading them keeps neighbouring ids from clustering.
    private static int mix(int key) {
        var h = key * GOLDEN;
        return h ^ (h >>> Short.SIZE);
    }
}
