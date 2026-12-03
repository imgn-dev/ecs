package be.imgn.ecs.benchmarks.groupoverhead;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The baselines of `GroupOverheadBenchmark` and `EmptyCommandsBenchmark`, handed over by [GroupOverheadBaselines]
/// and [EmptyCommandsBaselines] when the engine is built.
@Singleton
final class Baselines {
    private GeneratedSystem[] loops = new GeneratedSystem[0];
    private GeneratedSystem[] emptyCommandsLoops = new GeneratedSystem[0];
    private GeneratedSystem idiomatic = Harness.NO_SYSTEM;

    @Inject
    Baselines() {}

    void set(GeneratedSystem[] loops, GeneratedSystem idiomatic) {
        this.loops = loops;
        this.idiomatic = idiomatic;
    }

    void emptyCommandsLoops(GeneratedSystem[] loops) {
        emptyCommandsLoops = loops;
    }

    /// The 64 loops passing a buffer and a store, in the order the group runs the systems they reproduce.
    GeneratedSystem[] emptyCommandsLoops() {
        return emptyCommandsLoops;
    }

    /// The 64 loops, in the order the group runs the systems they reproduce.
    GeneratedSystem[] loops() {
        return loops;
    }

    GeneratedSystem idiomatic() {
        return idiomatic;
    }
}
