package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static be.imgn.gaia.core.base.Preconditions.checkState;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Query;
import be.imgn.ecs.World;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.ValueDescriptor;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/// The context a worker creates its instance of a `@Parallel` system with, on its own thread, when the engine is built:
/// the engine's component ids, world, store support and value descriptors; new queries, recorded for the instance; and
/// the engine-wide inert buffer, which never records and is never flushed, so a worker instance's stores refuse
/// writes. Closed once the instance exists: any call then throws [IllegalStateException].
final class WorkerContext implements EngineContext {

    private final WorldImpl world;
    private final CommandBuffer inert;
    private final Function<String, @Nullable ValueDescriptor> values;
    private final MemberInfo system;
    private final List<Query> queries = new ArrayList<>();
    private boolean closed;

    WorkerContext(
            WorldImpl world,
            CommandBuffer inert,
            Function<String, @Nullable ValueDescriptor> values,
            MemberInfo system) {
        this.world = world;
        this.inert = inert;
        this.values = values;
        this.system = system;
    }

    @Override
    public int componentId(String binaryName) {
        checkOpen();
        return world.componentId(binaryName);
    }

    @Override
    public World world() {
        checkOpen();
        return world;
    }

    @Override
    public StoreSupport stores() {
        checkOpen();
        return world.support();
    }

    @Override
    public int storeComponentId(MemberInfo member, String binaryName) {
        checkOpen();
        requireNonNull(member, "member");
        var id = world.componentId(requireNonNull(binaryName, "binaryName"));
        if (id < 0) {
            throw EngineImpl.noDescriptor(member, binaryName);
        }
        return id;
    }

    @Override
    public Commands commands(MemberInfo member) {
        checkOpen();
        requireNonNull(member, "member");
        return inert.commands();
    }

    @Override
    public Query query(MemberInfo member, String[] all, String[] none, String[] any) {
        return query(member, all, none, any, new String[0], new String[0]);
    }

    @Override
    public Query query(MemberInfo member, String[] all, String[] none, String[] any, String[] changed, String[] added) {
        checkOpen();
        requireNonNull(member, "member");
        var masks = world.masks(member.host() + "#" + member.method(), List.of(all), List.of(none), List.of(any), true);
        var changedIds = ids(member, changed);
        var addedIds = ids(member, added);
        var state = QueryState.create(
                world,
                masks,
                true,
                world.cursorPoolDepth(),
                changedIds.length == 0 ? new int[0][] : new int[][] {changedIds},
                addedIds.length == 0 ? new int[0][] : new int[][] {addedIds});
        world.listen(state);
        var query = state.query();
        queries.add(query);
        return query;
    }

    @Override
    public ValueDescriptor value(String binaryName) {
        checkOpen();
        requireNonNull(binaryName, "binaryName");
        var descriptor = values.apply(binaryName);
        if (descriptor == null) {
            throw new IllegalArgumentException("Value " + binaryName + " has no descriptor");
        }
        return descriptor;
    }

    // A worker instance exists only for a built @Parallel system, the one member this context knows.
    @Override
    public boolean builds(MemberInfo member) {
        checkOpen();
        requireNonNull(member, "member");
        checkArgument(member == system, "%s is not the system this worker instance is created for, %s", member, system);
        return true;
    }

    /// Closes the context and returns the queries it created, in creation order.
    Query[] close() {
        closed = true;
        return queries.toArray(Query[]::new);
    }

    private int[] ids(MemberInfo member, String[] components) {
        var ids = new int[components.length];
        for (var i = 0; i < ids.length; i++) {
            ids[i] = world.componentId(requireNonNull(components[i], "components contains null"));
            if (ids[i] < 0) {
                throw EngineImpl.noDescriptor(member, components[i]);
            }
        }
        return ids;
    }

    private void checkOpen() {
        checkState(!closed, "A worker's context is used only while its instance is created");
    }
}
