package be.imgn.ecs.tests.kinds;

import be.imgn.ecs.After;
import be.imgn.ecs.Before;
import be.imgn.ecs.Delta;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Interval;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Crate;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The allocation workload: per-entity systems in three phases, a no-entity system, interval systems firing every
/// second tick of 0.25, constraints and a flush point with nothing to apply.
@Singleton
public final class Rhythm {

    private int counted;
    private int paced;
    private long total;

    @Inject
    public Rhythm() {}

    @SteadyStart
    void lift(Crate crate) {
        crate.weight += 2;
    }

    @Steady
    @Before(method = "seal")
    void count() {
        counted++;
    }

    @Steady
    @Interval(0.5f)
    void pace(@Delta float delta) {
        paced++;
    }

    @Steady
    @Interval(0.5f)
    @After(method = "seal")
    void drop(Crate crate) {
        crate.weight--;
    }

    @Steady
    @Flush
    @After(method = "pace")
    void seal() {}

    @SteadyEnd
    void weigh(@Read Crate crate) {
        total += crate.weight;
    }

    /// Returns the runs of the no-entity system.
    ///
    /// @return the runs
    public int counted() {
        return counted;
    }

    /// Returns the runs of the no-entity interval system.
    ///
    /// @return the runs
    public int paced() {
        return paced;
    }

    /// Returns the weights summed after every tick.
    ///
    /// @return the total
    public long total() {
        return total;
    }
}
