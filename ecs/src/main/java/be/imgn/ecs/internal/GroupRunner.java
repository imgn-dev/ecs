package be.imgn.ecs.internal;

import be.imgn.ecs.spi.GeneratedSystem;
import org.jspecify.annotations.Nullable;

/// How a group ticks once the engine has workers, when it runs in parallel or holds `@Parallel` systems; any other
/// group keeps [SystemGroupImpl]'s own loop, untouched.
///
/// A parallel group runs its [ParallelGraph] on the [ParallelTick]: a `@Flush` system applies the buffers recorded
/// since the last flush point on the thread that completes it. A sequential group runs its systems in their defined
/// order on the thread that ticks, a `@Parallel` one as a one-node tick on the workers.
final class GroupRunner {

    private final WorldImpl world;
    private final ParallelTick parallel;
    private final FlushList flushes;
    // A parallel group's graph, or null for a sequential group.
    private final @Nullable TickGraph graph;
    // A parallel group: the position in the defined order of each graph node, -1 for a keyless node.
    private final int[] positions;
    // A sequential group: its systems, buffers, flags and flush points, and the one-node graph of each @Parallel one.
    private final GeneratedSystem[] systems;
    private final @Nullable CommandBuffer[] buffers;
    private final boolean[] active;
    private final int[] flushPoints;
    private final @Nullable TickGraph[] single;
    // The first position whose buffers no flush applied yet in this tick.
    private int unflushed;

    private GroupRunner(
            WorldImpl world,
            ParallelTick parallel,
            FlushList flushes,
            @Nullable TickGraph graph,
            int[] positions,
            SystemGroupImpl group,
            @Nullable TickGraph[] single) {
        this.world = world;
        this.parallel = parallel;
        this.flushes = flushes;
        this.graph = graph;
        this.positions = positions;
        var size = group.size();
        systems = new GeneratedSystem[size];
        buffers = new CommandBuffer[size];
        for (var position = 0; position < size; position++) {
            systems[position] = group.system(position);
            buffers[position] = group.buffer(position);
        }
        active = group.active();
        flushPoints = group.flushes();
        this.single = single;
    }

    /// Creates the runner of a parallel group.
    ///
    /// @param order the graph's nodes: each system's position in the group's defined order, `-1` for a keyless node
    /// @param successorStart the start of each node's successors, with one more element at the end
    /// @param successors the successors of every node, after the reduction
    /// @param nodes the `@Parallel` node of each position, else `null`
    static GroupRunner parallel(
            WorldImpl world,
            ParallelTick parallel,
            SystemGroupImpl group,
            int[] order,
            int[] successorStart,
            int[] successors,
            @Nullable ParallelNode[] nodes) {
        var size = group.size();
        var own = new CommandBuffer[size];
        for (var position = 0; position < size; position++) {
            own[position] = group.buffer(position);
        }
        var flushes = new FlushList(own, nodes);
        var tickNodes = new TickNode[order.length];
        var flushing = new boolean[order.length];
        var active = group.active();
        for (var node = 0; node < order.length; node++) {
            var position = order[node];
            if (position < 0) {
                tickNodes[node] = KeylessNode.INSTANCE;
            } else if (nodes[position] != null) {
                tickNodes[node] = nodes[position];
                flushing[node] = group.system(position).info().flush();
            } else {
                tickNodes[node] = new SystemNode(group.system(position), group.buffer(position), active, position);
                flushing[node] = group.system(position).info().flush();
            }
        }
        var holder = new GroupRunner[1];
        var tickGraph = new TickGraph(tickNodes, successorStart, successors, flushing, node -> holder[0].flushAt(node));
        parallel.prepare(tickGraph);
        var runner = new GroupRunner(world, parallel, flushes, tickGraph, order, group, new TickGraph[size]);
        holder[0] = runner;
        return runner;
    }

    /// Creates the runner of a sequential group holding `@Parallel` systems.
    ///
    /// @param nodes the `@Parallel` node of each position, else `null`
    static GroupRunner sequential(
            WorldImpl world, ParallelTick parallel, SystemGroupImpl group, @Nullable ParallelNode[] nodes) {
        var size = group.size();
        var own = new CommandBuffer[size];
        var single = new TickGraph[size];
        for (var position = 0; position < size; position++) {
            own[position] = group.buffer(position);
            var node = nodes[position];
            if (node != null) {
                single[position] = TickGraph.single(node);
                parallel.prepare(single[position]);
            }
        }
        return new GroupRunner(world, parallel, new FlushList(own, nodes), null, new int[0], group, single);
    }

    /// Ticks the group: the checks and the clamp of [SystemGroupImpl#tick(float)], its systems, the end-of-tick
    /// flush, then the counter's end-of-tick advance; a failure discards every buffer since the last flush.
    void tick(float delta) {
        SystemGroupImpl.checkTick(world, delta);
        world.clampIfDue();
        world.ticking(true);
        var completed = false;
        try {
            unflushed = 0;
            var graph = this.graph;
            if (graph != null) {
                parallel.run(graph, delta);
            } else {
                runSequentially(delta);
            }
            flushes.flush(world.flusher(), unflushed, systems.length);
            completed = true;
        } finally {
            if (!completed) {
                flushes.discard();
            }
            world.ticking(false);
            world.advance();
        }
    }

    private void runSequentially(float delta) {
        var nextFlush = 0;
        var flushAt = flushPoints.length == 0 ? -1 : flushPoints[0];
        for (var i = 0; i < systems.length; i++) {
            if (active[i]) {
                var graph = single[i];
                if (graph != null) {
                    parallel.run(graph, delta);
                } else {
                    var buffer = buffers[i];
                    if (buffer != null) {
                        buffer.recording(true);
                    }
                    systems[i].run(delta);
                    if (buffer != null) {
                        buffer.recording(false);
                    }
                }
            }
            if (i == flushAt) {
                flushes.flush(world.flusher(), unflushed, i + 1);
                unflushed = i + 1;
                flushAt = ++nextFlush < flushPoints.length ? flushPoints[nextFlush] : -1;
            }
        }
    }

    // A @Flush node of the parallel graph completed: the buffers since the last flush point, through its position.
    private void flushAt(int node) {
        var position = positions[node];
        flushes.flush(world.flusher(), unflushed, position + 1);
        unflushed = position + 1;
    }
}
