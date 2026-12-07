package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load15;
import be.imgn.ecs.benchmarks.components.LoadFields15;

/// System 15 of `independentSystems` and `independentLight`: it writes `Load15` alone, so no edge ties it to the
/// fifteen others.
final class Solo15 {

    @Independent
    void heavy(Load15 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load15 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields15 load, @Delta float delta) {
        load.v += delta;
    }
}
