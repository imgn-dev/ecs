package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load3;
import be.imgn.ecs.benchmarks.components.LoadFields3;

/// System 3 of `independentSystems` and `independentLight`: it writes `Load3` alone, so no edge ties it to the
/// fifteen others.
final class Solo3 {

    @Independent
    void heavy(Load3 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load3 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields3 load, @Delta float delta) {
        load.v += delta;
    }
}
