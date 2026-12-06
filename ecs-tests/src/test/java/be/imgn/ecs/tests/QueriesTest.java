package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Cursor;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Query;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Brain;
import be.imgn.ecs.tests.components.Burning;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Frozen;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Hitbox;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.ecs.tests.components.Temperature;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Queries as system parameters and between ticks, with the milestone's examples: pooled and dedicated cursors,
/// counts and membership, and the structure frozen while a cursor is open.
class QueriesTest {

    private static final int POINTS = 50;
    private static final int TICKS = 10_000;
    private static final int DEFAULT_DEPTH = 4;
    private static final int DEEPER = 8;

    private final Injector injector = Injector.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Store<Health> healths = world.store(Health.class);
    private final Store<Temperature> temperatures = world.store(Temperature.class);
    private final Store<Frozen> frozenTags = world.store(Frozen.class);

    @AfterEach
    void close() {
        injector.close();
    }

    // Decay costs every entity with health a point per tick; collide costs one more per hitbox reaching an active
    // enemy, over the enemies' three tables. The aloof enemies, out of reach, sit in rows whose index holds a hit
    // enemy in the first table, so a store reading positions from a previous table would hit them.
    @Test
    void collideHitsTheActiveEnemiesWithinReach() {
        entity(position(0, 0), hitbox(2));
        entity(position(3, 0), hitbox(0.5f));
        entity(position(10, 10), hitbox(1), velocity(0, 0));
        var near = entity(position(1, 1), health(), Enemy.class);
        var edge = entity(position(2, 0), health(), Enemy.class);
        var far = entity(position(3, 0), health(), Enemy.class);
        var thinking = entity(position(0, 1), health(), new Brain(), Enemy.class);
        var warm = entity(position(0, 1), health(), temperature(20), Enemy.class);
        var aloofThinker = entity(position(20, 20), health(), new Brain(), Enemy.class);
        var aloofWarm = entity(position(20, 20), health(), temperature(20), Enemy.class);
        var frozen = entity(position(1, 0), health(), Enemy.class, Frozen.class);
        var friend = entity(position(1, 0), health());
        var placeless = entity(health(), Enemy.class);

        engine.systems(Simulation.class).tick(1);

        for (var hit : new long[] {near, edge, far, thinking, warm}) {
            assertThat(points(hit)).isEqualTo(POINTS - 2);
        }
        for (var spared : new long[] {aloofThinker, aloofWarm, frozen, friend, placeless}) {
            assertThat(points(spared)).isEqualTo(POINTS - 1);
        }
    }

    // Without the pool reset after every call, the fifth call would find the pool exhausted.
    @Test
    void breakingOutOfAPooledLoopLeaksNothing() {
        for (var i = 0; i < 5; i++) {
            entity(temperature(i));
        }
        entity(hitbox(1));
        entity(hitbox(1), position(0, 0));
        var sweeping = engine.systems(Sweeping.class);

        for (var tick = 0; tick < TICKS; tick++) {
            sweeping.tick(1);
        }

        assertThat(injector.getInstance(Sweeper.class).found()).isEqualTo(5 * TICKS);
    }

    @Test
    void nestedPooledLoopsInASystem() {
        entity(hitbox(1));
        entity(temperature(1));
        entity(temperature(2));
        entity(temperature(3), Burning.class);
        entity(temperature(4), Burning.class);
        entity(temperature(5), health());
        entity(temperature(6), health(), Burning.class);

        engine.systems(Pairing.class).tick(1);

        var pairs = injector.getInstance(Pairs.class);
        assertThat(pairs.pairs()).isEqualTo(36);
        assertThat(pairs.ordered()).isEqualTo(15);
    }

    // The milestone's example between ticks: the removals recorded while the cursor is open are applied when it
    // returns, after the last next().
    @Test
    void structuralChangesWhileIteratingBetweenTicks() {
        var cold = entity(temperature(-5), Frozen.class);
        var thawed = entity(temperature(3), Frozen.class);
        var wounded = entity(temperature(10), health(), Frozen.class);
        var warm = entity(temperature(5));
        var frozen = world.query(Aspect.with(Frozen.class, Temperature.class));
        var temperature = world.newValue(Temperature.class);
        var seen = new ArrayList<Long>();

        var commands = world.commands();
        try (var cursor = frozen.cursor()) {
            while (cursor.next()) {
                assertThatThrownBy(() -> world.remove(cursor.entity(), Frozen.class))
                        .isInstanceOf(IllegalStateException.class);
                assertThatThrownBy(() -> frozenTags.remove(cursor.entity())).isInstanceOf(IllegalStateException.class);
                seen.add(cursor.entity());
                temperatures.read(cursor, temperature);
                if (temperature.celsius() > 0) {
                    frozenTags.remove(commands, cursor.entity());
                }
            }
            assertThat(frozenTags.has(thawed)).isFalse();
        }

        assertThat(seen).containsExactlyInAnyOrder(cold, thawed, wounded);
        assertThat(frozenTags.has(cold)).isTrue();
        assertThat(frozenTags.has(thawed)).isFalse();
        assertThat(frozenTags.has(wounded)).isFalse();
        assertThat(frozenTags.has(warm)).isFalse();
        assertThat(frozen.count()).isEqualTo(1);
        assertThat(points(wounded)).isEqualTo(POINTS);
        assertThat(celsius(wounded)).isEqualTo(10);
    }

    @Test
    void nestedPooledCursorsBetweenTicks() {
        var first = entity(position(0, 0), hitbox(1));
        var second = entity(position(1, 0), hitbox(1));
        var third = entity(position(2, 0), hitbox(1), Enemy.class);
        var bodies = world.query(Aspect.with(Position.class, Hitbox.class));
        var pairs = new HashSet<List<Long>>();

        for (var a = bodies.cursor(); a.next(); ) {
            for (var b = bodies.cursor(); b.next(); ) {
                pairs.add(List.of(a.entity(), b.entity()));
            }
        }

        assertThat(pairs).hasSize(9);
        assertThat(pairs.stream().map(List::getFirst)).containsOnly(first, second, third);
        // Every cursor returned: the structure is no longer frozen.
        assertThat(world.isAlive(world.create())).isTrue();
    }

    @Test
    void countsMembershipAndADedicatedCursor() {
        var frozenEntities = Set.of(
                entity(temperature(-1), Frozen.class),
                entity(temperature(-2), Frozen.class, Burning.class),
                entity(temperature(-3), Frozen.class, Burning.class, health()));
        var burning = entity(Burning.class);
        var frozen = world.query(Aspect.with(Frozen.class, Temperature.class));

        assertThat(world.query(Aspect.with(Burning.class)).count()).isEqualTo(3);
        assertThat(frozenEntities).allMatch(frozen::contains);
        assertThat(frozen.contains(burning)).isFalse();

        var scan = frozen.newCursor();
        assertThat(scanned(scan)).isEqualTo(frozenEntities);
        // Exhausted, the dedicated cursor no longer freezes anything, and starts over at its next next().
        var later = entity(temperature(-4), Frozen.class, Velocity.class);
        assertThat(frozen.contains(later)).isTrue();
        assertThat(scan.next()).isTrue();
        assertThatThrownBy(world::create).isInstanceOf(IllegalStateException.class);
        scan.close();
        world.create();
        assertThat(scanned(scan)).hasSize(4).contains(later);
    }

    @Test
    void thePoolHasTheDefaultDepth() {
        entity(temperature(1));
        var bodies = world.query(Aspect.with(Temperature.class));

        assertThat(nested(bodies, DEFAULT_DEPTH)).isTrue();
        assertThat(nested(bodies, DEFAULT_DEPTH + 1)).isFalse();
    }

    @Test
    void aDeeperPoolFromTheEngineConfig() {
        try (var deeper = Injector.builder()
                .bind(EngineConfig.class, EngineConfig.defaults().cursorPoolDepth(DEEPER))
                .build()) {
            var world = deeper.getInstance(Engine.class).world();
            world.add(world.create(), temperature(1));
            var bodies = world.query(Aspect.with(Temperature.class));

            assertThat(nested(bodies, DEEPER)).isTrue();
            assertThat(nested(bodies, DEEPER + 1)).isFalse();
            assertThat(world.isAlive(world.create())).isTrue();
        }
    }

    // Opens a pooled cursor at every depth, all positioned on a row, then closes them; false if the pool ran out.
    private static boolean nested(Query query, int depth) {
        var open = new ArrayList<Cursor>();
        try {
            for (var i = 0; i < depth; i++) {
                var cursor = query.cursor();
                open.add(cursor);
                assertThat(cursor.next()).isTrue();
            }
            return true;
        } catch (IllegalStateException e) {
            assertThat(e).hasMessageContaining("pooled cursors are all in use");
            return false;
        } finally {
            open.forEach(Cursor::close);
        }
    }

    private static Set<Long> scanned(Cursor cursor) {
        var entities = new HashSet<Long>();
        while (cursor.next()) {
            entities.add(cursor.entity());
        }
        return entities;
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

    private Hitbox hitbox(float radius) {
        var hitbox = world.newValue(Hitbox.class);
        hitbox.radius(radius);
        return hitbox;
    }

    private Temperature temperature(float celsius) {
        var temperature = world.newValue(Temperature.class);
        temperature.celsius(celsius);
        return temperature;
    }

    private int points(long entity) {
        var health = new Health();
        healths.read(entity, health);
        return health.points;
    }

    private float celsius(long entity) {
        var temperature = world.newValue(Temperature.class);
        temperatures.read(entity, temperature);
        return temperature.celsius();
    }
}
