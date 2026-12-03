package be.imgn.ecs.tests;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.inject.Inject;

/// The milestone's host over accessor components, with an injected dependency.
public final class Movement {

    private final PhysicsSettings settings;

    @Inject
    public Movement(PhysicsSettings settings) {
        this.settings = settings;
    }

    @Simulation
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        var step = delta * settings.timeScale();
        position.x(position.x() + velocity.dx() * step);
        position.y(position.y() + velocity.dy() * step);
    }
}
