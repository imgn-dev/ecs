package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load12;
import be.imgn.ecs.benchmarks.components.LoadFields12;

/// System 12 of `independentSystems` and `independentLight`: it writes `Load12` alone, so no edge ties it to the
/// fifteen others.
final class Solo12 {

    @Independent
    void heavy(Load12 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load12 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields12 load, @Delta float delta) {
        load.v += delta;
    }
}
