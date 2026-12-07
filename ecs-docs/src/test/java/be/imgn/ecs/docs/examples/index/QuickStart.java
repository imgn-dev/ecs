package be.imgn.ecs.docs.examples.index;

import be.imgn.ecs.Engine;
import be.imgn.ecs.Update;
import be.imgn.inject.Injector;

final class QuickStart {

    private QuickStart() {}

    static Position run() {
        try (var injector = Injector.create()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();

            var ship = world.create();
            world.add(ship, Position.class);
            var velocity = world.newValue(Velocity.class);
            velocity.dx(2);
            velocity.dy(1);
            world.add(ship, velocity);

            engine.systems(Update.class).tick(0.5f);

            var position = world.newValue(Position.class);
            world.store(Position.class).read(ship, position);
            // x() is 1, y() is 0.5
            return position;
        }
    }
}
