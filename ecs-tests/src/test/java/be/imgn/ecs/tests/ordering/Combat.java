package be.imgn.ecs.tests.ordering;

import be.imgn.ecs.After;
import be.imgn.ecs.Before;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.Update;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.components.Hitbox;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Targeting;
import be.imgn.inject.Inject;

/// The milestone's combat, with all three forms of constraint: `aim` runs before Movement's systems by the
/// tie-break, `collide` after them.
public final class Combat {

    private final Recorder recorder;

    @Inject
    public Combat(Recorder recorder) {
        this.recorder = recorder;
    }

    @Update
    @After(Movement.class)
    @Before(value = Effects.class, method = "explode")
    @Writes(Recorder.class)
    void collide(@Read Position position, @Read Hitbox hitbox, @EntityId long entity) {
        recorder.add("Combat.collide");
    }

    @Update
    @Before(method = "collide")
    @Writes(Recorder.class)
    void aim(Targeting targeting, @Read Position position) {
        targeting.cooldown = Math.max(0, targeting.cooldown - 1);
        recorder.add("Combat.aim");
    }
}
