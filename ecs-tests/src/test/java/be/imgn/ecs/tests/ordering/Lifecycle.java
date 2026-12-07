package be.imgn.ecs.tests.ordering;

import be.imgn.ecs.Commands;
import be.imgn.ecs.PostRender;
import be.imgn.ecs.PostUpdate;
import be.imgn.ecs.PreRender;
import be.imgn.ecs.PreUpdate;
import be.imgn.ecs.Render;
import be.imgn.ecs.Store;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.components.Flare;
import be.imgn.inject.Inject;

/// A system in each shipped phase. The pre-update one creates a flare through its buffer, which the update group's
/// flush point applies.
public final class Lifecycle {

    private final Recorder recorder;

    @Inject
    public Lifecycle(Recorder recorder) {
        this.recorder = recorder;
    }

    @PreUpdate
    @Writes(Recorder.class)
    void begin(Commands commands, Store<Flare> flares) {
        flares.add(commands, commands.create());
        recorder.add("Lifecycle.begin");
    }

    @PostUpdate
    @Writes(Recorder.class)
    void end() {
        recorder.add("Lifecycle.end");
    }

    @PreRender
    @Writes(Recorder.class)
    void prepare() {
        recorder.add("Lifecycle.prepare");
    }

    @Render
    @Writes(Recorder.class)
    void draw() {
        recorder.add("Lifecycle.draw");
    }

    @PostRender
    @Writes(Recorder.class)
    void present() {
        recorder.add("Lifecycle.present");
    }
}
