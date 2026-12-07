package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkState;

import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.spi.GeneratedSystem;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/// A system as the engine indexes it for handles: the system, its buffer, and the flag that activates it, the
/// element `index` of `flags`, its group's array for a grouped system, one of its own for a standalone one.
final class SystemEntry {

    private final WorldImpl world;
    private final GeneratedSystem system;
    // The system's buffer alone, for its own tick.
    private final @Nullable CommandBuffer[] own;
    private final boolean[] flags;
    private final int index;
    private final Optional<SystemGroup> group;
    // With workers, a @Parallel system's node and its one-node graph, for its own tick; else null.
    private @Nullable ParallelTick parallel;
    private @Nullable TickGraph single;
    private @Nullable ParallelNode node;

    SystemEntry(
            WorldImpl world,
            GeneratedSystem system,
            @Nullable CommandBuffer buffer,
            boolean[] flags,
            int index,
            Optional<SystemGroup> group) {
        this.world = world;
        this.system = system;
        own = new CommandBuffer[] {buffer};
        this.flags = flags;
        this.index = index;
        this.group = group;
    }

    WorldImpl world() {
        return world;
    }

    GeneratedSystem system() {
        return system;
    }

    Optional<SystemGroup> group() {
        return group;
    }

    boolean active() {
        return flags[index];
    }

    void active(boolean active) {
        flags[index] = active;
    }

    /// Ticks the system on its own: the group tick's checks in its order, then nothing while the system is inactive,
    /// else a tick of a group holding only it, whose failure discards only its buffer.
    void tick(float delta) {
        SystemGroupImpl.checkTick(world, delta);
        if (!flags[index]) {
            return;
        }
        var parallel = this.parallel;
        var single = this.single;
        var node = this.node;
        if (parallel != null && single != null && node != null) {
            SystemGroupImpl.tickParallel(world, parallel, single, node, delta);
        } else {
            SystemGroupImpl.tickOne(world, system, own, delta);
        }
    }

    /// Makes the system's own tick run on the workers, for a `@Parallel` system once the engine has workers.
    void parallel(ParallelTick parallel, ParallelNode node) {
        var single = TickGraph.single(node);
        parallel.prepare(single);
        this.parallel = parallel;
        this.single = single;
        this.node = node;
    }

    /// Returns the system's active flags and its index in them.
    boolean[] flags() {
        return flags;
    }

    int index() {
        return index;
    }

    /// Returns a system's host instance as an instance of the class a handle is looked up with.
    ///
    /// @throws IllegalArgumentException if the system has no host instance, or if it is not an instance of `host`,
    /// which happens only when the class comes from another class loader
    static <H> H bean(Class<H> host, GeneratedSystem system) {
        var bean = system.host();
        if (bean == null || !host.isInstance(bean)) {
            throw new IllegalArgumentException("System " + system.info() + " has no host instance of " + host
                    + (bean == null ? ": recompile its host with ecs-processor" : ", only one of " + bean.getClass()));
        }
        return host.cast(bean);
    }

    /// Checks that no observer and no tick runs, before a handle activates or deactivates systems at once.
    static void checkToggle(WorldImpl world) {
        checkState(!world.closed(), "The engine is closed: its systems are no longer activated or deactivated");
        checkState(
                !world.observing(),
                "Systems cannot be activated or deactivated from an observer: record it through the observer's"
                        + " Commands");
        checkState(
                !world.ticking(),
                "Systems cannot be activated or deactivated during a tick: record it through Commands");
    }
}
