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
            // A bottom-tested loop, not a for loop: when C2 inlines a field-shape system's run here (a group of one
            // or two system classes), inside a top-tested loop it leaves the cursor's per-row field stores in the
            // row loop instead of sinking them after it, which costs a third of the loop's speed.
            var systems = this.systems;
            if (systems.length != 0) {
                var i = 0;
                do {
                    systems[i].run(delta);
                } while (++i < systems.length);
            }
        } finally {
            engine.ticking(false);
        }
    }
}
