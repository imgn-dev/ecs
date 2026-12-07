package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load5;
import be.imgn.ecs.benchmarks.components.LoadFields5;

/// System 5 of `independentSystems` and `independentLight`: it writes `Load5` alone, so no edge ties it to the
/// fifteen others.
final class Solo5 {

    @Independent
    void heavy(Load5 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load5 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields5 load, @Delta float delta) {
        load.v += delta;
    }
}
