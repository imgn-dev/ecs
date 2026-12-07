package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load2;
import be.imgn.ecs.benchmarks.components.LoadFields2;

/// System 2 of `independentSystems` and `independentLight`: it writes `Load2` alone, so no edge ties it to the
/// fifteen others.
final class Solo2 {

    @Independent
    void heavy(Load2 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load2 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields2 load, @Delta float delta) {
        load.v += delta;
    }
}
