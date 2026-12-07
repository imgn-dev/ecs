package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load7;
import be.imgn.ecs.benchmarks.components.LoadFields7;

/// System 7 of `independentSystems` and `independentLight`: it writes `Load7` alone, so no edge ties it to the
/// fifteen others.
final class Solo7 {

    @Independent
    void heavy(Load7 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load7 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields7 load, @Delta float delta) {
        load.v += delta;
    }
}
