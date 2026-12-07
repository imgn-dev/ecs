package be.imgn.ecs.benchmarks.phased;

import be.imgn.ecs.After;
import be.imgn.ecs.Before;
import be.imgn.ecs.Commands;
import be.imgn.ecs.Flush;
import be.imgn.ecs.PostUpdate;
import be.imgn.ecs.PreUpdate;
import be.imgn.ecs.Update;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The four no-entity systems of `PhasedGroupBenchmark`: a counter per phase, and a flush point after the main
/// phase's per-entity systems, whose buffer stays empty. A singleton, so the equivalence test reads the counters the
/// generated systems wrote.
@Singleton
final class Ticks {
    private long pre;
    private long update;
    private long post;

    @Inject
    Ticks() {}

    /// Returns the sum of the counters.
    long total() {
        return pre + update + post;
    }

    @PreUpdate
    void countPre() {
        pre++;
    }

    @Update
    @Before(UpdateAccessor.class)
    void countUpdate() {
        update++;
    }

    @Update
    @Flush
    @After(UpdateAccessor.class)
    @After(UpdateField.class)
    void flush(Commands commands) {}

    @PostUpdate
    void countPost() {
        post++;
    }
}
