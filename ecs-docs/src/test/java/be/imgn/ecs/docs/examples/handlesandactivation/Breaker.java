package be.imgn.ecs.docs.examples.handlesandactivation;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Engine;
import be.imgn.ecs.Flush;
import be.imgn.inject.Inject;
import be.imgn.inject.Provider;

public class Breaker {
    private final Provider<Engine> engine;

    @Inject
    public Breaker(Provider<Engine> engine) {
        this.engine = engine;
    }

    @Shift
    @Flush
    void trip(Commands commands) {
        commands.deactivate(engine.get().system(Lamp.class, "glow"));
    }
}
