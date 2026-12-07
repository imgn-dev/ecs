package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load8;
import be.imgn.ecs.benchmarks.components.LoadFields8;

/// System 8 of `independentSystems` and `independentLight`: it writes `Load8` alone, so no edge ties it to the
/// fifteen others.
final class Solo8 {

    @Independent
    void heavy(Load8 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load8 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields8 load, @Delta float delta) {
        load.v += delta;
    }
}
