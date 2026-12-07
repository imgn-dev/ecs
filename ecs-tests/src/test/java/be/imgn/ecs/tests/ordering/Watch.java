package be.imgn.ecs.tests.ordering;

import be.imgn.ecs.After;
import be.imgn.ecs.Before;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Update;
import be.imgn.ecs.With;
import be.imgn.ecs.tests.components.Flare;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Counts the flares that exist just before the update group's flush point and just after it.
@Singleton
public final class Watch {

    private int early;
    private int late;

    @Inject
    public Watch() {}

    @Update
    @With(Flare.class)
    @Before(Spawning.class)
    void countEarly(@EntityId long entity) {
        early++;
    }

    @Update
    @With(Flare.class)
    @After(Spawning.class)
    void countLate(@EntityId long entity) {
        late++;
    }

    /// Returns the flares seen before the flush point, over every tick so far.
    ///
    /// @return the count
    public int early() {
        return early;
    }

    /// Returns the flares seen after the flush point, over every tick so far.
    ///
    /// @return the count
    public int late() {
        return late;
    }
}
