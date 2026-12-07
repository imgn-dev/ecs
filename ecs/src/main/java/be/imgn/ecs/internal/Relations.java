package be.imgn.ecs.internal;

import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/// The reverse index of a world's relationships, and the worklist of target destructions.
///
/// Per relationship component, an intrusive doubly linked list of sources per target, through `int` arrays indexed
/// by entity index: per target, its first source (index + 1, `0` when empty) and the target generation the list
/// belongs to; per source, the next source (index + 1, [#END] at the end of a list, `0` when unlinked, so
/// zero-filled arrays read as unlinked) and the previous one (index + 1, `0` at the head). A relationship's arrays
/// are allocated on its first link, sized to the entity records, and grow with them on later links, so linking
/// allocates nothing in steady state.
///
/// The world creates the index on the first link of any relationship, so a world where none is linked pays one null
/// check per destruction.
final class Relations {

    /// The next source of the last source of a list.
    static final int END = -1;

    private final EntityRecords records;
    // Indexed by relationship component id, each null until that relationship's first link.
    private final int[] @Nullable [] heads;
    private final int[] @Nullable [] headGenerations;
    private final int[] @Nullable [] next;
    private final int[] @Nullable [] previous;
    // The entities whose destruction is pending, first in first out, each pushed at most once per drain: an index
    // is marked while its entity is in the worklist or was taken from it, until the drain ends.
    private long[] work = new long[0];
    private boolean[] marked = new boolean[0];
    private int workHead;
    private int workTail;

    Relations(EntityRecords records, int components) {
        this.records = records;
        heads = new int[components][];
        headGenerations = new int[components][];
        next = new int[components][];
        previous = new int[components][];
    }

    /// Links a source at the head of its target's list; the source must not be linked.
    void link(int relation, int source, long target) {
        var capacity = records.capacity();
        var h = heads[relation];
        if (h == null || h.length < capacity) {
            h = allocate(relation, capacity);
        }
        var generations = arrays(headGenerations, relation);
        var n = arrays(next, relation);
        var p = arrays(previous, relation);
        var t = EntityRecords.index(target);
        var first = h[t];
        if (first != 0 && generations[t] == generation(target)) {
            p[first - 1] = source + 1;
            n[source] = first;
        } else {
            n[source] = END;
        }
        p[source] = 0;
        h[t] = source + 1;
        generations[t] = generation(target);
    }

    /// Unlinks a source from its target's list; nothing happens if it is not linked. A head whose generation differs
    /// from the target's is never edited, so a stale source never edits the list of a reused index.
    void unlink(int relation, int source, long target) {
        var n = next[relation];
        if (n == null || source >= n.length || n[source] == 0) {
            return;
        }
        var p = arrays(previous, relation);
        var following = n[source];
        var preceding = p[source];
        if (preceding != 0) {
            n[preceding - 1] = following;
        } else {
            var t = EntityRecords.index(target);
            var h = arrays(heads, relation);
            if (t < h.length && arrays(headGenerations, relation)[t] == generation(target) && h[t] == source + 1) {
                h[t] = following == END ? 0 : following;
            }
        }
        if (following != END) {
            p[following - 1] = preceding;
        }
        n[source] = 0;
        p[source] = 0;
    }

    /// Returns a target's first source as index + 1, or `0` if its list is empty or belongs to an earlier generation
    /// of its index.
    int first(int relation, long target) {
        var h = heads[relation];
        var t = EntityRecords.index(target);
        if (h == null || t >= h.length || h[t] == 0 || arrays(headGenerations, relation)[t] != generation(target)) {
            return 0;
        }
        return h[t];
    }

    /// Returns a linked source's next source as index + 1, [#END] at the end of its list, or `0` if it is not linked.
    int next(int relation, int source) {
        var n = next[relation];
        return n == null || source >= n.length ? 0 : n[source];
    }

    /// Returns a linked source's previous source as index + 1, or `0` at the head of its list or if it is not linked.
    int previous(int relation, int source) {
        var p = previous[relation];
        return p == null || source >= p.length ? 0 : p[source];
    }

    /// Empties a target's list and returns its first source as index + 1, or `0` if it had none; the sources stay
    /// linked to one another until [#detach(int, int)] takes them one by one.
    int takeList(int relation, long target) {
        var first = first(relation, target);
        if (first != 0) {
            arrays(heads, relation)[EntityRecords.index(target)] = 0;
        }
        return first;
    }

    /// Unlinks a source of a list emptied by [#takeList(int, long)] and returns the next one as index + 1, or `0` at
    /// the end.
    int detach(int relation, int source) {
        var n = arrays(next, relation);
        var following = n[source];
        n[source] = 0;
        arrays(previous, relation)[source] = 0;
        return following == END ? 0 : following;
    }

    /// Tells whether a relationship was ever linked, so its arrays exist.
    boolean linked(int relation) {
        return heads[relation] != null;
    }

    /// Adds an entity to the worklist, unless it is in it or was taken from it since the drain began.
    void push(long entity) {
        var index = EntityRecords.index(entity);
        var capacity = records.capacity();
        if (marked.length < capacity) {
            marked = Arrays.copyOf(marked, capacity);
            work = Arrays.copyOf(work, capacity);
        }
        if (marked[index]) {
            return;
        }
        marked[index] = true;
        work[workTail++] = entity;
    }

    /// Takes the oldest entity of the worklist, or returns `0L` if it is empty.
    long pop() {
        return workHead == workTail ? 0L : work[workHead++];
    }

    /// Ends a drain: unmarks every index pushed since it began and empties the worklist.
    void endDrain() {
        for (var k = 0; k < workTail; k++) {
            marked[EntityRecords.index(work[k])] = false;
        }
        workHead = 0;
        workTail = 0;
    }

    /// Returns the length of a relationship's arrays, or `0` before its first link; for tests.
    int length(int relation) {
        var h = heads[relation];
        return h == null ? 0 : h.length;
    }

    /// Returns the length of the worklist's arrays; for tests.
    int workCapacity() {
        return work.length;
    }

    private int[] allocate(int relation, int capacity) {
        heads[relation] = grow(heads[relation], capacity);
        headGenerations[relation] = grow(headGenerations[relation], capacity);
        next[relation] = grow(next[relation], capacity);
        previous[relation] = grow(previous[relation], capacity);
        return arrays(heads, relation);
    }

    private static int[] grow(int @Nullable [] array, int capacity) {
        return array == null ? new int[capacity] : Arrays.copyOf(array, capacity);
    }

    private static int[] arrays(int[] @Nullable [] arrays, int relation) {
        var array = arrays[relation];
        if (array == null) {
            throw new IllegalStateException("Relationship " + relation + " was never linked");
        }
        return array;
    }

    private static int generation(long entity) {
        return (int) (entity >>> Integer.SIZE);
    }
}
