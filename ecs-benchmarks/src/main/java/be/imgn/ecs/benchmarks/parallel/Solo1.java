package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load1;
import be.imgn.ecs.benchmarks.components.LoadFields1;

/// System 1 of `independentSystems` and `independentLight`: it writes `Load1` alone, so no edge ties it to the
/// fifteen others.
final class Solo1 {

    @Independent
    void heavy(Load1 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load1 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields1 load, @Delta float delta) {
        load.v += delta;
    }
}
