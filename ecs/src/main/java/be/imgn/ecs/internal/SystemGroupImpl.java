package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkState;

import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.spi.GeneratedSystem;

/// The systems of one group, in their defined order.
final class SystemGroupImpl implements SystemGroup {

    private final EngineImpl engine;
    private final GeneratedSystem[] systems;

    SystemGroupImpl(EngineImpl engine, GeneratedSystem[] systems) {
        this.engine = engine;
        this.systems = systems;
    }

    @Override
    public void tick(float delta) {
        // One comparison pair rejects negatives, infinities and NaN, which fails every comparison.
        if (!(delta >= 0f && delta <= Float.MAX_VALUE)) {
            throw new IllegalArgumentException("delta must be finite and not negative: " + delta);
        }
        checkState(!engine.ticking(), "A tick of this engine is running");
        engine.ticking(true);
        try {
            for (var system : systems) {
                system.run(delta);
            }
        } finally {
            engine.ticking(false);
        }
    }
}
