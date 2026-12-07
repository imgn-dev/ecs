package be.imgn.ecs.internal;

import org.jspecify.annotations.Nullable;

/// Applies a run of buffers to their world, in order, then closes their ranges. Every flush advances the world's
/// change counter before its first operation, empty or not, so what it applies is newer than the start of every
/// system that ran before it.
///
/// A buffer's range, resolution array and apply position are reset only once every buffer of the flush is applied,
/// so a later buffer resolves the handles an earlier one created. A flush that throws leaves what it applied
/// applied; the caller discards the buffers, which closes their ranges.
final class Flusher {

    private final StoreSupportImpl support;
    private boolean reversed;

    Flusher(StoreSupportImpl support) {
        this.support = support;
    }

    /// Applies the buffers from `from` (inclusive) to `to` (exclusive), skipping `null` ones, then resets them.
    void flush(@Nullable CommandBuffer[] buffers, int from, int to) {
        support.advanceCounter();
        if (reversed) {
            for (var i = to - 1; i >= from; i--) {
                apply(buffers[i]);
            }
        } else {
            for (var i = from; i < to; i++) {
                apply(buffers[i]);
            }
        }
        for (var i = from; i < to; i++) {
            var buffer = buffers[i];
            if (buffer != null) {
                buffer.reset();
            }
        }
    }

    /// Applies the buffers of every later flush in reverse order; for tests of the resolution rule.
    void reversed(boolean reversed) {
        this.reversed = reversed;
    }

    private static void apply(@Nullable CommandBuffer buffer) {
        if (buffer != null) {
            buffer.apply();
        }
    }
}
