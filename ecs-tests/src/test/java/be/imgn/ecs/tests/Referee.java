package be.imgn.ecs.tests;

import be.imgn.ecs.Engine;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Target;
import be.imgn.inject.Inject;
import be.imgn.inject.Provider;
import be.imgn.inject.Singleton;

/// A host that needs the engine, which depends on the hosts' contributions: it injects `Provider<Engine>`.
@Singleton
public final class Referee {

    private final Provider<Engine> engine;
    private int counted = -1;

    @Inject
    public Referee(Provider<Engine> engine) {
        this.engine = engine;
    }

    Engine engine() {
        return engine.get();
    }

    int counted() {
        return counted;
    }

    @Scoring
    void watch(@Read Target target) {
        counted = engine.get().world().entityCount();
    }
}
