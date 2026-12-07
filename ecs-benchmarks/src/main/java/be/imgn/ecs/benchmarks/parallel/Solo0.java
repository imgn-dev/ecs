package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load0;
import be.imgn.ecs.benchmarks.components.LoadFields0;

/// System 0 of `independentSystems` and `independentLight`: it writes `Load0` alone, so no edge ties it to the
/// fifteen others.
final class Solo0 {

    @Independent
    void heavy(Load0 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load0 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields0 load, @Delta float delta) {
        load.v += delta;
    }
}
