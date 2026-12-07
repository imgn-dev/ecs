package be.imgn.ecs.tests.ordering;

import be.imgn.ecs.Update;
import be.imgn.ecs.Writes;
import be.imgn.inject.Inject;

/// One no-entity system, which `Combat.collide` precedes.
public final class Effects {

    private final Recorder recorder;

    @Inject
    public Effects(Recorder recorder) {
        this.recorder = recorder;
    }

    @Update
    @Writes(Recorder.class)
    void explode() {
        recorder.add("Effects.explode");
    }
}
