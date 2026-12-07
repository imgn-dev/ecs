package be.imgn.ecs.tests.observers;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Engine;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.SystemHandle;
import be.imgn.ecs.tests.components.Chilled;
import be.imgn.inject.Inject;
import be.imgn.inject.Provider;
import org.jspecify.annotations.Nullable;

/// The milestone's `Freeze`: chilling an entity deactivates the drift through its buffer, a further round.
public final class Freeze {

    private final Provider<Engine> engine;
    private @Nullable SystemHandle<Drifter> drift;

    /// Creates the host.
    ///
    /// @param engine the engine, provided lazily since it depends on the hosts
    @Inject
    public Freeze(Provider<Engine> engine) {
        this.engine = engine;
    }

    @OnAdd(Chilled.class)
    void freeze(Commands commands) {
        var handle = drift;
        if (handle == null) {
            handle = engine.get().system(Drifter.class, "drift");
            drift = handle;
        }
        commands.deactivate(handle);
    }
}
