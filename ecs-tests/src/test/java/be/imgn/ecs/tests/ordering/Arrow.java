package be.imgn.ecs.tests.ordering;

import be.imgn.ecs.Writes;
import be.imgn.inject.Inject;

/// Draws the pointer in the last render phase, which follows the post-render phase through the empty overlay phase
/// alone; its name sorts before Lifecycle's.
public final class Arrow {

    private final Recorder recorder;

    @Inject
    public Arrow(Recorder recorder) {
        this.recorder = recorder;
    }

    @Pointer
    @Writes(Recorder.class)
    void point() {
        recorder.add("Arrow.point");
    }
}
