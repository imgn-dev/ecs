package be.imgn.ecs.docs.examples.parallelism;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;

final class Simulation {
    private Simulation() {}

    static Outcome run(EngineConfig config, int ticks) {
        try (var injector = Injector.builder().bind(EngineConfig.class, config).build()) {
            var engine = injector.getInstance(Engine.class);
            populate(engine.world());
            var sim = engine.systems(Sim.class);
            for (int tick = 0; tick < ticks; tick++) {
                sim.tick(1 / 60f);
            }
            return Outcome.of(engine.world(), injector.getInstance(ScoreBoard.class));
        }
    }

    private static void populate(World world) {
        var position = world.newValue(Position.class);
        var velocity = world.newValue(Velocity.class);
        var health = world.newValue(Health.class);
        for (int i = 0; i < 10_000; i++) {
            long ship = world.create();
            velocity.dx(i % 7);
            velocity.dy(i % 3);
            health.points(1 + i % 5);
            world.add(ship, position);
            world.add(ship, velocity);
            world.add(ship, health);
        }
    }

    record Outcome(int entities, double sumOfX, int published) {
        static Outcome of(World world, ScoreBoard board) {
            var sum = 0.0;
            var position = world.newValue(Position.class);
            var positions = world.store(Position.class);
            try (var cursor = world.query(Aspect.with(Position.class)).cursor()) {
                while (cursor.next()) {
                    positions.read(cursor, position);
                    sum += position.x();
                }
            }
            return new Outcome(world.entityCount(), sum, board.published());
        }
    }
}
