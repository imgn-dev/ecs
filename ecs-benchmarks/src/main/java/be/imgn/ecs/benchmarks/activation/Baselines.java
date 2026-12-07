package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The baselines of the milestone 5 benchmarks, handed over by [ActivationBaselines] when the engine is built.
@Singleton
final class Baselines {

    /// The number of systems of `ActivationBenchmark`'s groups.
    static final int ACTIVATION = 32;

    private Loops.Switched accessor = new Loops.Switched(new GeneratedSystem[0]);
    private Loops.Switched field = accessor;
    private Loops.Switched idiomatic = accessor;
    private GeneratedSystem[] single = new GeneratedSystem[0];

    @Inject
    Baselines() {}

    void set(Loops.Switched accessor, Loops.Switched field, Loops.Switched idiomatic, GeneratedSystem[] single) {
        this.accessor = accessor;
        this.field = field;
        this.idiomatic = idiomatic;
        this.single = single.clone();
    }

    Loops.Switched accessor() {
        return accessor;
    }

    Loops.Switched field() {
        return field;
    }

    Loops.Switched idiomatic() {
        return idiomatic;
    }

    /// The single loops of `SystemTickBenchmark`: accessor, field and idiomatic.
    GeneratedSystem single(int index) {
        return single[index];
    }
}
