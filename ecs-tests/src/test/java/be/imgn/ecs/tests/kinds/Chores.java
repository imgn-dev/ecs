package be.imgn.ecs.tests.kinds;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Query;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Crate;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// No-entity systems taking the world, a buffer, a store and a query, each counting its runs.
@Singleton
public final class Chores {

    private int worldRuns;
    private int commandRuns;
    private int storeRuns;
    private int queryRuns;
    private int entities;
    private int crates;

    @Inject
    public Chores() {}

    @Chore
    void census(World world) {
        worldRuns++;
        entities = world.entityCount();
    }

    @Chore
    void hire(Commands commands) {
        commandRuns++;
        commands.create();
    }

    @Chore
    void pack(Commands commands, Store<Crate> stock) {
        storeRuns++;
        stock.add(commands, commands.create());
    }

    @Chore
    void inventory(@With(Crate.class) Query stock) {
        queryRuns++;
        crates = stock.count();
    }

    /// Returns the runs of each system: with the world, the buffer, the store and the query.
    ///
    /// @return the runs
    public int[] runs() {
        return new int[] {worldRuns, commandRuns, storeRuns, queryRuns};
    }

    /// Returns the entity count the world system last saw.
    ///
    /// @return the count
    public int entities() {
        return entities;
    }

    /// Returns the crate count the query system last saw.
    ///
    /// @return the count
    public int crates() {
        return crates;
    }
}
