package be.imgn.ecs.benchmarks.iteration;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The baselines of `IterationBenchmark`, handed over by [IterationBaselines] when the engine is built: `move`'s
/// loops alone, and the phased group's three loops of each, run in order by a [Sequence].
@Singleton
final class Baselines {
    private GeneratedSystem accessor = Harness.NO_SYSTEM;
    private GeneratedSystem field = Harness.NO_SYSTEM;
    private GeneratedSystem idiomatic = Harness.NO_SYSTEM;
    private GeneratedSystem phasedAccessor = Harness.NO_SYSTEM;
    private GeneratedSystem phasedField = Harness.NO_SYSTEM;
    private GeneratedSystem phasedIdiomatic = Harness.NO_SYSTEM;

    @Inject
    Baselines() {}

    void set(GeneratedSystem accessor, GeneratedSystem field, GeneratedSystem idiomatic) {
        this.accessor = accessor;
        this.field = field;
        this.idiomatic = idiomatic;
    }

    void setPhased(GeneratedSystem[] accessor, GeneratedSystem[] field, GeneratedSystem idiomatic) {
        phasedAccessor = new Sequence(accessor);
        phasedField = new Sequence(field);
        phasedIdiomatic = idiomatic;
    }

    GeneratedSystem accessor(boolean phased) {
        return phased ? phasedAccessor : accessor;
    }

    GeneratedSystem field(boolean phased) {
        return phased ? phasedField : field;
    }

    GeneratedSystem idiomatic(boolean phased) {
        return phased ? phasedIdiomatic : idiomatic;
    }
}
