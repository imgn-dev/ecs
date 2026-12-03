package be.imgn.ecs.internal;

import be.imgn.ecs.components.EnemyDescriptor;
import be.imgn.ecs.components.FrozenDescriptor;
import be.imgn.ecs.components.Health;
import be.imgn.ecs.components.HealthDescriptor;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionDescriptor;
import be.imgn.ecs.components.VelocityDescriptor;

/// A world of every hand-written component, tags included, and readers of its cells.
final class Fixtures {

    private Fixtures() {}

    static WorldImpl world() {
        return WorldImplTest.world(
                new PositionDescriptor(),
                new VelocityDescriptor(),
                new HealthDescriptor(),
                new EnemyDescriptor(),
                new FrozenDescriptor());
    }

    static int id(WorldImpl world, Class<?> component) {
        return world.componentId(component.getName());
    }

    static Position position(WorldImpl world, float x, float y) {
        var position = world.newValue(Position.class);
        position.x(x);
        position.y(y);
        return position;
    }

    static Health health(int points, int armor, String title) {
        var health = new Health();
        health.points = points;
        health.equip(armor, title);
        return health;
    }

    static float x(WorldImpl world, long entity) {
        var table = world.tableOf(entity);
        return table.floats(table.column(id(world, Position.class)))[world.rowOf(entity)];
    }

    static float y(WorldImpl world, long entity) {
        var table = world.tableOf(entity);
        return table.floats(table.column(id(world, Position.class)) + 1)[world.rowOf(entity)];
    }

    static int points(WorldImpl world, long entity) {
        var table = world.tableOf(entity);
        return table.ints(table.column(id(world, Health.class)) + 1)[world.rowOf(entity)];
    }

    /// The armor and title of an entity's health, as `Health.describe()` gives them.
    static String described(WorldImpl world, long entity) {
        var table = world.tableOf(entity);
        var first = table.column(id(world, Health.class));
        return table.references(first + 2)[world.rowOf(entity)] + ":" + table.ints(first)[world.rowOf(entity)];
    }
}
