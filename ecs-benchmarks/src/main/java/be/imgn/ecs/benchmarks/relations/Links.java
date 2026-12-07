package be.imgn.ecs.benchmarks.relations;

import java.util.Arrays;

/// A hand-written reverse index of one relationship, as the engine keeps it: per target index, the first source;
/// per source index, the next and previous sources of its target's list, sources linked at the head.
final class Links {
    private static final int INITIAL = 1024;

    private long[] first = new long[INITIAL];
    private long[] next = new long[INITIAL];
    private long[] previous = new long[INITIAL];

    long first(long target) {
        var index = (int) target;
        return index < first.length ? first[index] : 0L;
    }

    long next(long source) {
        return next[(int) source];
    }

    /// Links a source at the head of its target's list.
    void link(long source, long target) {
        grow(Math.max((int) source, (int) target));
        var head = first[(int) target];
        next[(int) source] = head;
        previous[(int) source] = 0L;
        if (head != 0L) {
            previous[(int) head] = source;
        }
        first[(int) target] = source;
    }

    /// Unlinks a source from its target's list.
    void unlink(long source, long target) {
        var before = previous[(int) source];
        var after = next[(int) source];
        if (before == 0L) {
            first[(int) target] = after;
        } else {
            next[(int) before] = after;
        }
        if (after != 0L) {
            previous[(int) after] = before;
        }
        next[(int) source] = 0L;
        previous[(int) source] = 0L;
    }

    /// Forgets a destroyed target's list.
    void clear(long target) {
        if ((int) target < first.length) {
            first[(int) target] = 0L;
        }
    }

    private void grow(int index) {
        if (index >= first.length) {
            var capacity = Math.max(first.length * 2, index + 1);
            first = Arrays.copyOf(first, capacity);
            next = Arrays.copyOf(next, capacity);
            previous = Arrays.copyOf(previous, capacity);
        }
    }
}
