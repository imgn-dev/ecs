package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load6;
import be.imgn.ecs.benchmarks.components.LoadFields6;

/// System 6 of `independentSystems` and `independentLight`: it writes `Load6` alone, so no edge ties it to the
/// fifteen others.
final class Solo6 {

    @Independent
    void heavy(Load6 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load6 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields6 load, @Delta float delta) {
        load.v += delta;
    }
}
