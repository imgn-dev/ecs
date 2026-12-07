package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load13;
import be.imgn.ecs.benchmarks.components.LoadFields13;

/// System 13 of `independentSystems` and `independentLight`: it writes `Load13` alone, so no edge ties it to the
/// fifteen others.
final class Solo13 {

    @Independent
    void heavy(Load13 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load13 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields13 load, @Delta float delta) {
        load.v += delta;
    }
}
