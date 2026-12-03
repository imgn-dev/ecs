package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkState;

import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/// The ids of a world's command buffers, from 0 to 2^31 − 1, each issued once and never reused once retired, so a
/// provisional handle of a retired id never reaches a live buffer.
final class BufferIds {

    private static final long LIMIT = 1L << 31;
    private static final int INITIAL_CAPACITY = 16;

    // Indexed by id minus base; a retired id maps to null.
    private @Nullable CommandBuffer[] byId = new CommandBuffer[INITIAL_CAPACITY];
    private int base;
    private long next;

    /// Issues the next id to a buffer.
    ///
    /// @throws IllegalStateException if every id was issued
    int issue(CommandBuffer buffer) {
        checkState(next < LIMIT, "The world's command buffer ids are exhausted");
        var index = (int) (next - base);
        if (index == byId.length) {
            byId = Arrays.copyOf(byId, index * 2);
        }
        byId[index] = buffer;
        return (int) next++;
    }

    /// Tells whether an id is left to issue.
    boolean available() {
        return next < LIMIT;
    }

    /// Retires an issued id: it never maps to a buffer again.
    void retire(int id) {
        byId[id - base] = null;
    }

    /// Returns the buffer holding an id, or `null` if the id is retired or was never issued.
    @Nullable
    CommandBuffer get(int id) {
        var index = id - base;
        return Integer.compareUnsigned(index, (int) (next - base)) < 0 ? byId[index] : null;
    }

    /// Sets the first id to issue, before any is; for tests of exhaustion, which would otherwise take 2^31 ids.
    void next(int id) {
        checkState(next == base, "Buffer ids were already issued");
        base = id;
        next = id;
    }
}
