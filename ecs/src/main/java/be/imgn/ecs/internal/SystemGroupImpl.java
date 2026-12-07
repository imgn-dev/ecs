package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkState;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.HostHandle;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.spi.GeneratedSystem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/// The systems of one group, in their defined order, each with its buffer (`null` for a system without `Commands`
/// or `Store` parameter) and its active flag, and its flush points: the positions of its `@Flush` systems,
/// ascending. A flush point belongs to the schedule: it applies whether or not its system did anything that tick (an
/// interval system that does not fire returns at once from `run`, an inactive system does not run).
final class SystemGroupImpl implements SystemGroup {

    private final String name;
    private final WorldImpl world;
    private final Flusher flusher;
    private final GeneratedSystem[] systems;
    private final @Nullable CommandBuffer[] buffers;
    private final int[] flushes;
    private final boolean[] active;
    // Whether a system of the group has a buffer. Without one, a tick runs the systems and then a flush over no buffer:
    // the same flush (the counter's advance, the observers' passes), without walking a buffer array of nulls.
    private final boolean buffered;
    // The positions of each host's systems, by host binary name, in every phase of the group.
    private final Map<String, int[]> hosts = new HashMap<>();
    // With workers, how the group ticks when it runs in parallel or holds @Parallel systems; else null, and the loop
    // below runs it.
    private @Nullable GroupRunner runner;

    SystemGroupImpl(
            String name, WorldImpl world, GeneratedSystem[] systems, @Nullable CommandBuffer[] buffers, int[] flushes) {
        this.name = name;
        this.world = world;
        flusher = world.flusher();
        this.systems = systems;
        this.buffers = buffers;
        this.flushes = flushes;
        active = new boolean[systems.length];
        Arrays.fill(active, true);
        var buffered = false;
        for (var buffer : buffers) {
            buffered |= buffer != null;
        }
        this.buffered = buffered;
        var positions = new HashMap<String, List<Integer>>();
        for (var i = 0; i < systems.length; i++) {
            positions
                    .computeIfAbsent(systems[i].info().host(), host -> new ArrayList<>())
                    .add(i);
        }
        positions.forEach((host, indices) ->
                hosts.put(host, indices.stream().mapToInt(Integer::intValue).toArray()));
    }

    @Override
    public void tick(float delta) {
        var runner = this.runner;
        if (runner != null) {
            runner.tick(delta);
            return;
        }
        checkTick(world, delta);
        world.clampIfDue();
        world.ticking(true);
        // One try around the whole loop, not one per system, which would change what C2 makes of the loop.
        var completed = false;
        try {
            // A bottom-tested loop, not a for loop: when C2 inlines a field-shape system's run here (a group of one
            // or two system classes), inside a top-tested loop it leaves the cursor's per-row field stores in the
            // row loop instead of sinking them after it, which costs a third of the loop's speed.
            var systems = this.systems;
            if (systems.length != 0 && !buffered) {
                var active = this.active;
                var i = 0;
                do {
                    if (active[i]) {
                        systems[i].run(delta);
                    }
                } while (++i < systems.length);
                flusher.flush(buffers, 0, 0);
            } else if (systems.length != 0) {
                runBuffered(systems, delta);
            }
            completed = true;
        } finally {
            if (!completed) {
                discard(buffers);
            }
            world.ticking(false);
            // The end of the tick, completed or failed: a change made after it never carries a start of this tick.
            world.advance();
        }
    }

    @Override
    public <H> HostHandle<H> host(Class<H> host) {
        requireNonNull(host, "host");
        var indices = hosts.get(host.getName());
        if (indices == null) {
            throw new IllegalArgumentException(host.getName() + " has no system in group " + name);
        }
        return new HostView<>(this, host.getName(), indices, SystemEntry.bean(host, systems[indices[0]]));
    }

    /// Checks a tick, of a group or of one system, in the order both document: the delta, then a closed engine, then
    /// a running tick, then a running observer, then an open cursor.
    static void checkTick(WorldImpl world, float delta) {
        // One comparison pair rejects negatives, infinities and NaN, which fails every comparison.
        if (!(delta >= 0f && delta <= Float.MAX_VALUE)) {
            throw new IllegalArgumentException("delta must be finite and not negative: " + delta);
        }
        checkState(!world.closed(), "The engine is closed");
        checkState(!world.ticking(), "A tick of this engine is running");
        checkState(
                !world.observing(),
                "A tick cannot be started from an observer; toggle systems through the observer's Commands");
        checkState(world.openCursors() == 0, "A cursor opened between ticks is open: close it before ticking");
    }

    /// Ticks a `@Parallel` system with workers as a group holding only it, once [#checkTick] passed and the system is
    /// active: [#tickOne]'s steps, the system running as a one-node tick on the workers, its chunk buffers flushed.
    static void tickParallel(WorldImpl world, ParallelTick parallel, TickGraph graph, ParallelNode node, float delta) {
        world.clampIfDue();
        world.ticking(true);
        var completed = false;
        try {
            parallel.run(graph, delta);
            var buffers = node.buffers();
            world.flusher().flush(buffers, 0, buffers.length);
            completed = true;
        } finally {
            if (!completed) {
                discard(node.buffers());
            }
            world.ticking(false);
            world.advance();
        }
    }

    /// Ticks one system as a group holding only it, once [#checkTick] passed and the system is active: the clamp,
    /// the tick flag, the system's run with its buffer recording, the flush of that buffer, then the end-of-tick
    /// advance of the counter; a failure discards only that buffer. It is the per-system part of [#tick]'s
    /// loop, kept apart so the loop keeps the shape C2 compiles best: a change to what a tick does around a
    /// system belongs in both.
    ///
    /// @param own the system's buffer alone, `{null}` for a system without one
    static void tickOne(WorldImpl world, GeneratedSystem system, @Nullable CommandBuffer[] own, float delta) {
        world.clampIfDue();
        world.ticking(true);
        var completed = false;
        try {
            var buffer = own[0];
            if (buffer != null) {
                buffer.recording(true);
            }
            system.run(delta);
            if (buffer != null) {
                buffer.recording(false);
            }
            // A flush even without a buffer: it advances the counter as every flush does.
            world.flusher().flush(own, 0, 1);
            completed = true;
        } finally {
            if (!completed) {
                discard(own);
            }
            world.ticking(false);
            world.advance();
        }
    }

    // A failed tick discards every buffer it ran: what an earlier flush applied stays, the rest is dropped and its
    // provisional handles are stale. Discarding never throws, so the failure that stopped the tick propagates.
    static void discard(@Nullable CommandBuffer[] buffers) {
        for (var buffer : buffers) {
            if (buffer != null) {
                buffer.recording(false);
                buffer.discard();
            }
        }
    }

    /// Makes the group tick through a runner, once the engine has workers; at engine build.
    void runner(GroupRunner runner) {
        this.runner = runner;
    }

    String name() {
        return name;
    }

    WorldImpl world() {
        return world;
    }

    /// Returns the active flags, by position in the defined order; shared with the handles, never copied.
    boolean[] active() {
        return active;
    }

    /// Returns the system at a position in the defined order.
    GeneratedSystem system(int position) {
        return systems[position];
    }

    /// Returns the buffer of the system at a position in the defined order.
    @Nullable
    CommandBuffer buffer(int position) {
        return buffers[position];
    }

    /// Returns the number of systems in the group.
    int size() {
        return systems.length;
    }

    // Runs the active systems, each buffer recording during its system's run, and applies the buffers at each flush
    // point and at the end of the tick.
    private void runBuffered(GeneratedSystem[] systems, float delta) {
        var buffers = this.buffers;
        var flushes = this.flushes;
        var active = this.active;
        var unapplied = 0;
        var nextFlush = 0;
        var flushAt = flushes.length == 0 ? -1 : flushes[0];
        var i = 0;
        do {
            // Read once per system per tick: a flush may apply a deactivation of a later system.
            if (active[i]) {
                var buffer = buffers[i];
                if (buffer != null) {
                    buffer.recording(true);
                }
                systems[i].run(delta);
                if (buffer != null) {
                    buffer.recording(false);
                }
            }
            if (i == flushAt) {
                flusher.flush(buffers, unapplied, i + 1);
                unapplied = i + 1;
                flushAt = ++nextFlush < flushes.length ? flushes[nextFlush] : -1;
            }
        } while (++i < systems.length);
        flusher.flush(buffers, unapplied, systems.length);
    }

    /// Returns the group's systems, in their defined order; for tests.
    GeneratedSystem[] systems() {
        return systems.clone();
    }

    /// Returns the group's flush points; for tests.
    int[] flushes() {
        return flushes.clone();
    }
}
