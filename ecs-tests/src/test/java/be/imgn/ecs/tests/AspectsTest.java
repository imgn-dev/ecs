package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Engine;
import be.imgn.ecs.Store;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Brain;
import be.imgn.ecs.tests.components.Burning;
import be.imgn.ecs.tests.components.Dead;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Frozen;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Poisoned;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Systems filtered by aspects, with the milestone's examples, and optional components, over tables that match and
/// tables that do not.
class AspectsTest {

    private static final int POINTS = 50;

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final SystemGroup simulation = engine.systems(Simulation.class);
    private final Store<Health> healths = world.store(Health.class);
    private final Store<Brain> brains = world.store(Brain.class);
    private final Store<Position> positions = world.store(Position.class);
    private final Store<Velocity> velocities = world.store(Velocity.class);

    @AfterEach
    void close() {
        injector.close();
    }

    // Decay costs every entity with health a point per tick; hurt costs one more to the burning or poisoned enemies
    // that are not frozen.
    @Test
    void hurtTakesTheEnemiesTheMethodAspectSelects() {
        var burning = entity(health(), Enemy.class, Burning.class);
        var poisoned = entity(health(), Enemy.class, Poisoned.class);
        var both = entity(health(), Enemy.class, Burning.class, Poisoned.class);
        var thinking = entity(health(), new Brain(), Enemy.class, Burning.class);
        var frozen = entity(health(), Enemy.class, Burning.class, Frozen.class);
        var unharmed = entity(health(), Enemy.class);
        var friend = entity(health(), Burning.class, Poisoned.class);

        simulation.tick(1);
        simulation.tick(1);

        for (var hurt : new long[] {burning, poisoned, both, thinking}) {
            assertThat(points(hurt)).isEqualTo(POINTS - 4);
        }
        for (var spared : new long[] {frozen, unharmed, friend}) {
            assertThat(points(spared)).isEqualTo(POINTS - 2);
        }
    }

    @Test
    void thinkTakesTheActiveEnemiesOfTheReusableAspect() {
        var ahead = entity(new Brain(), position(1, 0), Enemy.class);
        var behind = entity(new Brain(), position(-1, 0), Enemy.class);
        var wounded = entity(new Brain(), position(1, 0), health(), Enemy.class);
        var frozen = entity(new Brain(), position(1, 0), Enemy.class, Frozen.class);
        var friend = entity(new Brain(), position(1, 0));
        var placeless = entity(new Brain(), Enemy.class);

        simulation.tick(1);
        simulation.tick(1);

        assertThat(state(ahead)).isEqualTo(2);
        assertThat(state(behind)).isEqualTo(-2);
        assertThat(state(wounded)).isEqualTo(2);
        assertThat(state(frozen)).isZero();
        assertThat(state(friend)).isZero();
        assertThat(state(placeless)).isZero();
    }

    @Test
    void theReusableAspectExcludesTheDead() {
        var dead = entity(new Brain(), Enemy.class, Dead.class);
        var frozen = entity(new Brain(), Enemy.class, Frozen.class);
        var active = entity(new Brain(), Enemy.class);
        var friend = entity(new Brain());

        var pondering = engine.systems(Pondering.class);
        pondering.tick(1);
        pondering.tick(1);

        assertThat(world.isAlive(dead)).isTrue();
        assertThat(state(dead)).isZero();
        assertThat(state(frozen)).isZero();
        assertThat(state(active)).isEqualTo(2);
        assertThat(state(friend)).isZero();
    }

    @Test
    void buryDestroysTheDeadAndThinkRunsOnTheLivingInOneTick() {
        var dead = entity(new Brain(), position(1, 0), Enemy.class, Dead.class);
        var alive = entity(new Brain(), position(1, 0), Enemy.class);

        simulation.tick(1);

        assertThat(world.isAlive(dead)).isFalse();
        assertThat(state(alive)).isEqualTo(1);
    }

    @Test
    void buryDestroysTheDeadOfEveryTable() {
        var tagged = entity(Dead.class);
        var wounded = entity(health(), Dead.class);
        var placed = entity(position(3, 4), Enemy.class, Dead.class);
        var living = entity(health(), Enemy.class);
        var count = world.entityCount();

        simulation.tick(1);

        assertThat(world.isAlive(tagged)).isFalse();
        assertThat(world.isAlive(wounded)).isFalse();
        assertThat(world.isAlive(placed)).isFalse();
        assertThat(world.isAlive(living)).isTrue();
        assertThat(world.entityCount()).isEqualTo(count - 3);
    }

    @Test
    void driftMovesByAnOptionalVelocity() {
        var still = entity(position(1, 2));
        var moving = entity(position(1, 2), velocity(2, -4));
        var enemy = entity(position(5, 5), velocity(1, 1), Enemy.class);
        var stillEnemy = entity(position(7, 7), Enemy.class);
        var placeless = entity(velocity(3, 3));

        engine.systems(Drifting.class).tick(0.5f);

        assertThat(positionOf(still)).isEqualTo(new float[] {1, 2});
        assertThat(positionOf(moving)).isEqualTo(new float[] {2, 0});
        assertThat(positionOf(enemy)).isEqualTo(new float[] {5.5f, 5.5f});
        assertThat(positionOf(stillEnemy)).isEqualTo(new float[] {7, 7});
        assertThat(positions.has(placeless)).isFalse();
        assertThat(velocityOf(placeless)).isEqualTo(new float[] {3, 3});
    }

    // A @Nullable component of each shape, Health a field class and Velocity an accessor interface, written where
    // the entity has it.
    @Test
    void writableOptionalComponentsOfBothShapes() {
        var brain = new Brain();
        brain.state = 3;
        var alone = entity(brain);
        var wounded = entity(brain, health());
        var moving = entity(brain, velocity(1, 1));
        var both = entity(brain, health(), velocity(1, 1));
        var mindlessHealth = entity(health());
        var mindlessVelocity = entity(velocity(1, 1));

        var tending = engine.systems(Tending.class);
        tending.tick(1);
        tending.tick(1);

        assertThat(state(alone)).isEqualTo(3);
        assertThat(points(wounded)).isEqualTo(POINTS + 6);
        assertThat(velocityOf(moving)).isEqualTo(new float[] {7, 1});
        assertThat(points(both)).isEqualTo(POINTS + 6);
        assertThat(velocityOf(both)).isEqualTo(new float[] {7, 1});
        assertThat(points(mindlessHealth)).isEqualTo(POINTS);
        assertThat(velocityOf(mindlessVelocity)).isEqualTo(new float[] {1, 1});
    }

    private long entity(Object... components) {
        var entity = world.create();
        for (var component : components) {
            if (component instanceof Class<?> type) {
                world.add(entity, type);
            } else {
                world.add(entity, component);
            }
        }
        return entity;
    }

    private static Health health() {
        var health = new Health();
        health.points = POINTS;
        return health;
    }

    private Position position(float x, float y) {
        var position = world.newValue(Position.class);
        position.x(x);
        position.y(y);
        return position;
    }

    private Velocity velocity(float dx, float dy) {
        var velocity = world.newValue(Velocity.class);
        velocity.dx(dx);
        velocity.dy(dy);
        return velocity;
    }

    private int points(long entity) {
        var health = new Health();
        healths.read(entity, health);
        return health.points;
    }

    private int state(long entity) {
        var brain = new Brain();
        brains.read(entity, brain);
        return brain.state;
    }

    private float[] positionOf(long entity) {
        var position = world.newValue(Position.class);
        positions.read(entity, position);
        return new float[] {position.x(), position.y()};
    }

    private float[] velocityOf(long entity) {
        var velocity = world.newValue(Velocity.class);
        velocities.read(entity, velocity);
        return new float[] {velocity.dx(), velocity.dy()};
    }
}
