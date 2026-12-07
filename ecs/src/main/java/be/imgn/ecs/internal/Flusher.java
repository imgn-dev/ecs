package be.imgn.ecs.internal;

import org.jspecify.annotations.Nullable;

/// Applies a run of buffers to their world, in order, then closes their ranges. Every flush advances the world's
/// change counter before its first operation, empty or not, so what it applies is newer than the start of every
/// system that ran before it.
///
/// Each buffer applied is a round: the observers of its events run right after it. Once every buffer is applied,
/// passes apply the observers' own buffers, each as a further round, until a pass applies none.
///
/// A buffer's range, resolution array and apply position are reset only once every buffer of the flush is applied and
/// its last pass ended, so a later buffer, or an observer's in a later pass, resolves the handles an earlier one
/// created. A flush that throws leaves what it applied applied and discards the observers' pending events and buffers;
/// the caller discards its own buffers, which closes their ranges.
final class Flusher {

    private final WorldImpl world;
    private final StoreSupportImpl support;
    private boolean reversed;

    Flusher(WorldImpl world, StoreSupportImpl support) {
        this.world = world;
        this.support = support;
    }

    /// Applies the buffers from `from` (inclusive) to `to` (exclusive), skipping `null` ones, runs the observers'
    /// rounds and passes, then resets them.
    void flush(@Nullable CommandBuffer[] buffers, int from, int to) {
        support.advanceCounter();
        var observers = world.observers();
        var completed = false;
        try {
            if (reversed) {
                for (var i = to - 1; i >= from; i--) {
                    apply(buffers[i], observers);
                }
            } else {
                for (var i = from; i < to; i++) {
                    apply(buffers[i], observers);
                }
            }
            if (observers != null) {
                observers.passes();
            }
            completed = true;
        } finally {
            if (!completed && observers != null) {
                observers.fail();
            }
        }
        for (var i = from; i < to; i++) {
            var buffer = buffers[i];
            if (buffer != null) {
                buffer.reset();
            }
        }
        if (observers != null) {
            observers.reset();
        }
    }

    /// Applies the buffers of every later flush in reverse order; for tests of the resolution rule.
    void reversed(boolean reversed) {
        this.reversed = reversed;
    }

    private static void apply(@Nullable CommandBuffer buffer, @Nullable Observers observers) {
        if (buffer != null) {
            buffer.apply();
            if (observers != null) {
                observers.round();
            }
        }
    }
}
