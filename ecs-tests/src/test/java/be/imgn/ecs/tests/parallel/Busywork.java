package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Changed;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Flush;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.Parallel;
import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Render;
import be.imgn.ecs.Template;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.parallel.components.Glint;
import be.imgn.ecs.tests.parallel.components.Grain;
import be.imgn.ecs.tests.parallel.components.Mote;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The zero-allocation workload with workers: in the parallel `@Busy`, a provider of the tick number, a `@Parallel`
/// system recording a constant churn from rows that move between chunks, a `@Parallel` system using a `Query`, a
/// `@Changed` system, a `@Flush` spawning a glint an observer sees, and a system destroying the glints; in the
/// sequential `@Render`, a `@Parallel` system.
@Singleton
public final class Busywork {

    /// How many rows record a create and a destroy each tick.
    public static final int CHURNING = 200;

    private final Template glint;
    private volatile int rows;
    private int phase;
    private int noticed;
    private int glinted;

    /// Creates the host, with the template of its glints.
    ///
    /// @param world the world
    @Inject
    public Busywork(World world) {
        glint = world.template().tag(Glint.class).build();
    }

    /// Sets how many mote rows the workload has, so the churning rows alternate between the first and the last ones.
    ///
    /// @param rows the row count
    public void rows(int rows) {
        this.rows = rows;
    }

    /// Returns how many rows the `@Changed` system saw.
    ///
    /// @return the count
    public int noticed() {
        return noticed;
    }

    /// Returns how many glints the observer saw.
    ///
    /// @return the count
    public int glints() {
        return glinted;
    }

    @Busy
    @Phase
    int phase() {
        return ++phase;
    }

    @Busy
    @Parallel
    void churn(@Read Mote mote, @Phase int phase, Commands commands) {
        var index = mote.count();
        var first = phase % 2 == 0;
        if (first ? index < CHURNING : index >= rows - CHURNING) {
            commands.destroy(commands.create());
        }
    }

    @Busy
    @Parallel
    void tally(Grain grain, @With(Mote.class) Query motes) {
        grain.value(motes.count());
    }

    @Busy
    @Changed(Grain.class)
    void notice(@Read Grain grain) {
        noticed++;
    }

    @Busy
    @Flush
    void spark(Commands commands) {
        commands.spawn(glint);
    }

    @Busy
    @With(Glint.class)
    void fade(@EntityId long entity, Commands commands) {
        commands.destroy(entity);
    }

    @Render
    @Parallel
    void glow(@Read Mote mote, @Read Grain grain) {}

    @OnAdd(Glint.class)
    void glinted(@EntityId long entity) {
        glinted++;
    }
}
