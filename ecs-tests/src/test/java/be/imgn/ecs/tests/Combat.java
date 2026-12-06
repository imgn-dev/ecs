package be.imgn.ecs.tests;

import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Hitbox;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.inject.Inject;

/// The milestone's query parameter: every entity with a hitbox hits the active enemies within its reach, read
/// through stores at the query's cursor.
public final class Combat {

    private final Position other;
    private final Health health = new Health();

    @Inject
    public Combat(World world) {
        other = world.newValue(Position.class);
    }

    @Simulation
    void collide(
            @Read Position position,
            @Read Hitbox hitbox,
            @ActiveEnemy @With({Position.class, Health.class}) Query enemies,
            @Read Store<Position> positions,
            Store<Health> healths) {
        for (var cursor = enemies.cursor(); cursor.next(); ) {
            positions.read(cursor, other);
            if (hits(position, hitbox, other)) {
                healths.read(cursor.entity(), health);
                health.points--;
                healths.write(cursor.entity(), health);
            }
        }
    }

    private static boolean hits(Position position, Hitbox hitbox, Position other) {
        var dx = other.x() - position.x();
        var dy = other.y() - position.y();
        return dx * dx + dy * dy <= hitbox.radius() * hitbox.radius();
    }
}
