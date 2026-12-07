package be.imgn.ecs.benchmarks.values;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The baselines of the milestone 6 benchmarks, handed over by [ValueBaselines] when the engine is built: for
/// `ProvidedValueBenchmark`, then `ObjectValueBenchmark` (non-`@Nullable`, then `@Nullable`), the accessor, field and
/// idiomatic loops.
@Singleton
final class Baselines {
    private GeneratedSystem[] alpha = {Harness.NO_SYSTEM, Harness.NO_SYSTEM, Harness.NO_SYSTEM};
    private GeneratedSystem[] camera = alpha;
    private GeneratedSystem[] nullableCamera = alpha;

    @Inject
    Baselines() {}

    void set(GeneratedSystem[] alpha, GeneratedSystem[] camera, GeneratedSystem[] nullableCamera) {
        this.alpha = alpha.clone();
        this.camera = camera.clone();
        this.nullableCamera = nullableCamera.clone();
    }

    /// `ProvidedValueBenchmark`'s loop: 0 accessor, 1 field, 2 idiomatic.
    GeneratedSystem alpha(int index) {
        return alpha[index];
    }

    /// `ObjectValueBenchmark`'s loop: 0 accessor, 1 field, 2 idiomatic.
    GeneratedSystem camera(boolean nullable, int index) {
        return (nullable ? nullableCamera : camera)[index];
    }
}
