package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load14;
import be.imgn.ecs.benchmarks.components.LoadFields14;

/// System 14 of `independentSystems` and `independentLight`: it writes `Load14` alone, so no edge ties it to the
/// fifteen others.
final class Solo14 {

    @Independent
    void heavy(Load14 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load14 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields14 load, @Delta float delta) {
        load.v += delta;
    }
}
