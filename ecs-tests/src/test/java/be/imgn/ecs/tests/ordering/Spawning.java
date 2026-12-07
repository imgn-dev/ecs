package be.imgn.ecs.tests.ordering;

import be.imgn.ecs.After;
import be.imgn.ecs.Commands;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.Update;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.components.Portal;
import be.imgn.inject.Inject;

/// A flush point placed by a constraint and the tie-break: after Combat's systems, so after Movement's too, and after
/// `Effects.explode` by key; everything recorded before it in the tick applies right after it.
public final class Spawning {

    private final Recorder recorder;

    @Inject
    public Spawning(Recorder recorder) {
        this.recorder = recorder;
    }

    @Update
    @Flush
    @After(Combat.class)
    @Writes(Recorder.class)
    void spawn(Commands commands, @Read Store<Portal> portals) {
        recorder.add("Spawning.spawn");
    }
}
