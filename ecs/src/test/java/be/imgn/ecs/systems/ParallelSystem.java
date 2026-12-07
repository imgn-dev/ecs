package be.imgn.ecs.systems;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Query;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionImpl;
import be.imgn.ecs.components.PositionStore;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.Queries;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.Table;

/// `ParallelHost.step(Position, @EntityId long, @Delta float, Commands, @Read Store<Position>, Query)` as a
/// `@Parallel` system, hand-written in the generated shape: the sequential `run(delta)`, and the four entry points
/// the engine uses with workers.
public final class ParallelSystem extends GeneratedSystem {
    private static final String[] POSITION = {Position.class.getName()};

    private final ParallelHost host;
    private final int position;
    private final Commands commands;
    private final PositionStore positions;
    private final Query query;
    private final PositionImpl positionImpl = new PositionImpl();
    private float nodeDelta;

    public ParallelSystem(
            SystemInfo info, ParallelHost host, int position, Commands commands, PositionStore positions, Query query) {
        super(info, host);
        this.host = host;
        this.position = position;
        this.commands = commands;
        this.positions = positions;
        this.query = query;
    }

    /// Creates the primary instance from the engine's context.
    public static ParallelSystem create(SystemInfo info, ParallelHost host, EngineContext context) {
        var id = context.componentId(POSITION[0]);
        var commands = context.commands(info);
        return new ParallelSystem(
                info,
                host,
                id,
                commands,
                new PositionStore(context.stores(), id, true, commands),
                context.query(info, POSITION, new String[0], new String[0]));
    }

    public Query query() {
        return query;
    }

    @Override
    public void run(float delta) {
        if (!host.open()) {
            return;
        }
        Queries.begin(query);
        try {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                rows(table, 0, table.size(), delta, commands);
            }
        } finally {
            Queries.end(query);
        }
    }

    @Override
    public void run(Table table, int fromRow, int toRow, Commands chunkCommands) {
        rows(table, fromRow, toRow, nodeDelta, chunkCommands);
    }

    @Override
    public GeneratedSystem newWorkerInstance(EngineContext context) {
        host.instanceCreated();
        return create(info(), host, context);
    }

    @Override
    public boolean openNode(float delta) {
        if (!host.open()) {
            return false;
        }
        nodeDelta = delta;
        Queries.begin(query);
        return true;
    }

    @Override
    public void prepareChunks(GeneratedSystem primary) {
        nodeDelta = ((ParallelSystem) primary).nodeDelta;
        host.prepare();
        Queries.begin(query);
    }

    private void rows(Table table, int from, int to, float delta, Commands commands) {
        if (from == to) {
            return;
        }
        positionImpl.$attach(table, table.column(position));
        var entities = table.entities();
        for (var row = from; row < to; row++) {
            positionImpl.$row(row);
            host.step(positionImpl, entities[row], delta, commands, positions, query);
            Queries.reset(query);
        }
    }
}
