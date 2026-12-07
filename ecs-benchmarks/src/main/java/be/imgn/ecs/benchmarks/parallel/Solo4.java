package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load4;
import be.imgn.ecs.benchmarks.components.LoadFields4;

/// System 4 of `independentSystems` and `independentLight`: it writes `Load4` alone, so no edge ties it to the
/// fifteen others.
final class Solo4 {

    @Independent
    void heavy(Load4 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load4 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields4 load, @Delta float delta) {
        load.v += delta;
    }
}
