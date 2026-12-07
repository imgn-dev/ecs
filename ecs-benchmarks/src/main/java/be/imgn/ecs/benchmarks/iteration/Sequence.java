package be.imgn.ecs.benchmarks.iteration;

import static be.imgn.ecs.benchmarks.Harness.NO_HOST;
import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.spi.GeneratedSystem;

/// The phased group's baselines run as one: each loop in order, through `GeneratedSystem.run`, in the bottom-tested
/// loop the group's runner uses.
final class Sequence extends GeneratedSystem {
    private final GeneratedSystem[] loops;

    Sequence(GeneratedSystem... loops) {
        super(baseline(Sequence.class.getName(), "run"), NO_HOST);
        this.loops = loops.clone();
    }

    @Override
    public void run(float delta) {
        var loops = this.loops;
        var i = 0;
        do {
            loops[i].run(delta);
        } while (++i < loops.length);
    }
}
