package be.imgn.ecs.systems;

import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemContribution;
import java.util.function.Function;

/// A contribution creating whatever systems a test gives it.
public final class Contribution extends SystemContribution {
    private final Function<EngineContext, GeneratedSystem[]> systems;

    public Contribution(Function<EngineContext, GeneratedSystem[]> systems) {
        this.systems = systems;
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        return systems.apply(context);
    }
}
