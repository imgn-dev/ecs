package be.imgn.ecs.tests.kinds;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Interval;
import be.imgn.ecs.tests.components.Crate;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;

/// Interval systems, a no-entity one and a per-entity one per interval, recording the delta of each run.
@Singleton
public final class Metronome {

    private final List<Float> beats = new ArrayList<>();
    private final List<Float> steps = new ArrayList<>();

    @Inject
    public Metronome() {}

    @Paced
    @Interval(0.5f)
    void beat(@Delta float delta) {
        beats.add(delta);
    }

    @Paced
    @Interval(0.5f)
    void step(Crate crate, @Delta float delta) {
        steps.add(delta);
    }

    @Measured
    @Interval(0.375f)
    void measure(@Delta float delta) {
        beats.add(delta);
    }

    @Measured
    @Interval(0.375f)
    void stride(Crate crate, @Delta float delta) {
        steps.add(delta);
    }

    /// Returns the deltas the no-entity systems ran with, in order.
    ///
    /// @return the deltas
    public List<Float> beats() {
        return List.copyOf(beats);
    }

    /// Returns the deltas the per-entity systems ran with, one per run and entity, in order.
    ///
    /// @return the deltas
    public List<Float> steps() {
        return List.copyOf(steps);
    }
}
