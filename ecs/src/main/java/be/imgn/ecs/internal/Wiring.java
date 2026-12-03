package be.imgn.ecs.internal;

import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.inject.Default;
import be.imgn.inject.Provides;
import java.util.Set;

/// The default bindings of the engine, each losing to any other binding of its key.
///
/// The two empty sets let an application without components or without systems still build: any `@IntoSet`
/// contribution of the same key replaces them.
public final class Wiring {

    private Wiring() {}

    @Provides
    @Default
    static EngineConfig engineConfig() {
        return EngineConfig.defaults();
    }

    @Provides
    @Default
    static Set<ComponentDescriptor> componentDescriptors() {
        return Set.of();
    }

    @Provides
    @Default
    static Set<SystemContribution> systemContributions() {
        return Set.of();
    }
}
