package be.imgn.ecs.benchmarks.fragmentation;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The baselines of `FragmentationBenchmark`, handed over by [FragmentationBaselines] when the engine is built.
@Singleton
final class Baselines {
    private GeneratedSystem accessor = Harness.NO_SYSTEM;
    private GeneratedSystem field = Harness.NO_SYSTEM;
    private GeneratedSystem idiomatic = Harness.NO_SYSTEM;

    @Inject
    Baselines() {}

    void set(GeneratedSystem accessor, GeneratedSystem field, GeneratedSystem idiomatic) {
        this.accessor = accessor;
        this.field = field;
        this.idiomatic = idiomatic;
    }

    GeneratedSystem accessor() {
        return accessor;
    }

    GeneratedSystem field() {
        return field;
    }

    GeneratedSystem idiomatic() {
        return idiomatic;
    }
}
