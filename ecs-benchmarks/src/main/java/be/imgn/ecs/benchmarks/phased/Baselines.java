package be.imgn.ecs.benchmarks.phased;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The baselines of `PhasedGroupBenchmark`, handed over by [PhasedBaselines] when the engine is built.
@Singleton
final class Baselines {
    private GeneratedSystem[] loops = {};
    private GeneratedSystem idiomatic = Harness.NO_SYSTEM;

    @Inject
    Baselines() {}

    void set(GeneratedSystem[] loops, GeneratedSystem idiomatic) {
        this.loops = loops.clone();
        this.idiomatic = idiomatic;
    }

    /// The hand-written loops and steps, in the group's defined order.
    GeneratedSystem[] loops() {
        return loops.clone();
    }

    GeneratedSystem idiomatic() {
        return idiomatic;
    }
}
