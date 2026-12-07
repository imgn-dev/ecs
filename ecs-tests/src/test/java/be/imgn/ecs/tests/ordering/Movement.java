package be.imgn.ecs.tests.ordering;

import be.imgn.ecs.Delta;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Interval;
import be.imgn.ecs.Read;
import be.imgn.ecs.Update;
import be.imgn.ecs.Without;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.components.Frozen;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.inject.Inject;

/// The vision's movement in the shipped update group: a per-entity system, a filtered one, a no-entity one and an
/// interval one, all unconstrained, so they run in declaration order.
public final class Movement {

    private final Recorder recorder;

    @Inject
    public Movement(Recorder recorder) {
        this.recorder = recorder;
    }

    @Update
    @Writes(Recorder.class)
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
        recorder.add("Movement.move");
    }

    @Update
    @Without(Frozen.class)
    @Writes(Recorder.class)
    void friction(Velocity velocity, @EntityId long entity) {
        velocity.dx(velocity.dx() * 0.5f);
        recorder.add("Movement.friction");
    }

    @Update
    @Writes(Recorder.class)
    void countFrames() {
        recorder.add("Movement.countFrames");
    }

    @Update
    @Interval(0.5f)
    @Writes(Recorder.class)
    void autosave(@Delta float delta) {
        recorder.add("Movement.autosave(" + delta + ")");
    }
}
