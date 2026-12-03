package be.imgn.ecs.internal;

import be.imgn.ecs.EngineConfig;
import be.imgn.inject.Default;
import be.imgn.inject.Provides;

/// The default bindings of the engine, each losing to any other binding of its key.
public final class Wiring {

    private Wiring() {}

    @Provides
    @Default
    static EngineConfig engineConfig() {
        return EngineConfig.defaults();
    }
}
