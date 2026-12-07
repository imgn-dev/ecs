package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load11;
import be.imgn.ecs.benchmarks.components.LoadFields11;

/// System 11 of `independentSystems` and `independentLight`: it writes `Load11` alone, so no edge ties it to the
/// fifteen others.
final class Solo11 {

    @Independent
    void heavy(Load11 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load11 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields11 load, @Delta float delta) {
        load.v += delta;
    }
}
