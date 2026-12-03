package be.imgn.ecs.benchmarks.fieldkinds;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The baselines of `FieldKindsBenchmark`, handed over by [FieldKindsBaselines] when the engine is built.
@Singleton
final class Baselines {
    private GeneratedSystem mixedAccessor = Harness.NO_SYSTEM;
    private GeneratedSystem mixedField = Harness.NO_SYSTEM;
    private GeneratedSystem mixedIdiomatic = Harness.NO_SYSTEM;
    private GeneratedSystem wideAccessor = Harness.NO_SYSTEM;
    private GeneratedSystem wideField = Harness.NO_SYSTEM;
    private GeneratedSystem wideIdiomatic = Harness.NO_SYSTEM;

    @Inject
    Baselines() {}

    void mixed(GeneratedSystem accessor, GeneratedSystem field, GeneratedSystem idiomatic) {
        mixedAccessor = accessor;
        mixedField = field;
        mixedIdiomatic = idiomatic;
    }

    void wide(GeneratedSystem accessor, GeneratedSystem field, GeneratedSystem idiomatic) {
        wideAccessor = accessor;
        wideField = field;
        wideIdiomatic = idiomatic;
    }

    GeneratedSystem accessor(Workload workload) {
        return workload == Workload.MIXED ? mixedAccessor : wideAccessor;
    }

    GeneratedSystem field(Workload workload) {
        return workload == Workload.MIXED ? mixedField : wideField;
    }

    GeneratedSystem idiomatic(Workload workload) {
        return workload == Workload.MIXED ? mixedIdiomatic : wideIdiomatic;
    }
}
