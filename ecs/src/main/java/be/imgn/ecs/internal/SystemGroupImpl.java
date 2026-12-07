package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkState;

import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.spi.GeneratedSystem;
import org.jspecify.annotations.Nullable;

/// The systems of one group, in their defined order, each with its buffer (`null` for a system without `Commands`
/// or `Store` parameter), and its flush points: the positions of its `@Flush` systems, ascending. A flush point
/// belongs to the schedule: it applies whether or not its system did anything that tick (an interval system that does
/// not fire returns at once from `run`).
final class SystemGroupImpl implements SystemGroup {

    private final WorldImpl world;
    private final Flusher flusher;
    private final GeneratedSystem[] systems;
    private final @Nullable CommandBuffer[] buffers;
    private final int[] flushes;

    SystemGroupImpl(WorldImpl world, GeneratedSystem[] systems, @Nullable CommandBuffer[] buffers, int[] flushes) {
        this.world = world;
        flusher = world.flusher();
        this.systems = systems;
        this.buffers = buffers;
        this.flushes = flushes;
    }

    @Override
    public void tick(float delta) {
        // One comparison pair rejects negatives, infinities and NaN, which fails every comparison.
        if (!(delta >= 0f && delta <= Float.MAX_VALUE)) {
            throw new IllegalArgumentException("delta must be finite and not negative: " + delta);
        }
        checkState(!world.ticking(), "A tick of this engine is running");
        checkState(world.openCursors() == 0, "A cursor opened between ticks is open: close it before ticking");
        world.ticking(true);
        // One try around the whole loop, not one per system, which would change what C2 makes of the loop.
        var completed = false;
        try {
            // A bottom-tested loop, not a for loop: when C2 inlines a field-shape system's run here (a group of one
            // or two system classes), inside a top-tested loop it leaves the cursor's per-row field stores in the
            // row loop instead of sinking them after it, which costs a third of the loop's speed.
            var systems = this.systems;
            if (systems.length != 0) {
                var buffers = this.buffers;
                var flushes = this.flushes;
                var unapplied = 0;
                var nextFlush = 0;
                var flushAt = flushes.length == 0 ? -1 : flushes[0];
                var i = 0;
                do {
                    var buffer = buffers[i];
                    if (buffer != null) {
                        buffer.recording(true);
                    }
                    systems[i].run(delta);
                    if (buffer != null) {
                        buffer.recording(false);
                    }
                    if (i == flushAt) {
                        flusher.flush(buffers, unapplied, i + 1);
                        unapplied = i + 1;
                        flushAt = ++nextFlush < flushes.length ? flushes[nextFlush] : -1;
                    }
                } while (++i < systems.length);
                flusher.flush(buffers, unapplied, systems.length);
            }
            completed = true;
        } finally {
            if (!completed) {
                discard();
            }
            world.ticking(false);
        }
    }

    /// Returns the group's systems, in their defined order; for tests.
    GeneratedSystem[] systems() {
        return systems.clone();
    }

    /// Returns the group's flush points; for tests.
    int[] flushes() {
        return flushes.clone();
    }

    // A failed tick discards every buffer of the group: what an earlier flush applied stays, the rest is dropped and
    // its provisional handles are stale. Discarding never throws, so the failure that stopped the tick propagates.
    private void discard() {
        for (var buffer : buffers) {
            if (buffer != null) {
                buffer.recording(false);
                buffer.discard();
            }
        }
    }
}
