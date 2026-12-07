package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Load10;
import be.imgn.ecs.benchmarks.components.LoadFields10;

/// System 10 of `independentSystems` and `independentLight`: it writes `Load10` alone, so no edge ties it to the
/// fifteen others.
final class Solo10 {

    @Independent
    void heavy(Load10 load, @Delta float delta) {
        load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }

    @IndependentLight
    void light(Load10 load, @Delta float delta) {
        load.v(load.v() + delta);
    }

    @IndependentLightFields
    void lightFields(LoadFields10 load, @Delta float delta) {
        load.v += delta;
    }
}
