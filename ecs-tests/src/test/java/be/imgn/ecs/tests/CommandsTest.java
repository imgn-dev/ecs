package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.Store;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.Readings.HealthReading;
import be.imgn.ecs.tests.Readings.PositionReading;
import be.imgn.ecs.tests.Saboteur.Sabotage;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Portal;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.ecs.tests.components.Target;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Structural changes recorded by systems through `Commands` and stores, applied at the end of the tick or at a
/// `@Flush`, with the milestone's examples.
class CommandsTest {

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final SystemGroup simulation = engine.systems(Simulation.class);
    private final Store<Position> positions = world.store(Position.class);
    private final Store<Health> healths = world.store(Health.class);
    private final Store<Target> targets = world.store(Target.class);
    private final Readings readings = injector.getInstance(Readings.class);

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void decayThenRespawnThroughProvisionalHandles() {
        var first = spawn(1, 5, 6);
        var second = spawn(2, 7, 8);
        var third = spawn(3, 9, 10);

        simulation.tick(1);

        assertThat(world.isAlive(first)).isFalse();
        assertThat(points(second)).isEqualTo(1);
        assertThat(points(third)).isEqualTo(2);
        assertThat(world.entityCount()).isEqualTo(3);
        var respawned = healthsRead();
        respawned.keySet().removeAll(List.of(second, third));
        assertThat(respawned).hasSize(1).containsValue(Respawn.FULL);
        assertRespawned(respawned.keySet().iterator().next());

        simulation.tick(1);
        simulation.tick(1);

        assertThat(List.of(first, second, third)).noneMatch(world::isAlive);
        var healths = healthsRead();
        assertThat(healths.values()).containsExactlyInAnyOrder(Respawn.FULL - 2, Respawn.FULL - 1, Respawn.FULL);
        healths.keySet().forEach(this::assertRespawned);
    }

    @Test
    void pointsSpreadOverAHundredRespawnOnePercentPerTick() {
        var spawned = new ArrayList<Long>();
        for (var i = 0; i < 200; i++) {
            spawned.add(spawn(1 + i % 100, i, i));
        }

        for (var tick = 1; tick <= 100; tick++) {
            simulation.tick(1);

            assertThat(world.entityCount()).isEqualTo(200);
            assertThat(spawned.stream().filter(world::isAlive)).hasSize(200 - 2 * tick);
        }
        // An entity that started at p respawned at tick p, so it holds p again after a hundred ticks.
        var count = healthsRead().values().stream()
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        assertThat(count)
                .hasSize(100)
                .allSatisfy((points, entities) -> assertThat(entities).isEqualTo(2));
    }

    @Test
    void chaseReadsTheTargetThroughAStore() {
        var goal = entity(new Spot(10, 20));
        var chaser = entity(new Spot(0, 0), target(goal));
        var lost = world.create();
        var dead = entity(new Spot(1, 1), target(lost));
        world.destroy(lost);
        var placeless = entity(new Spot(2, 2), target(world.create()));

        simulation.tick(1);

        // From the origin, the first step is the pace times the goal.
        var x = 10 * Chase.PACE;
        var y = 20 * Chase.PACE;
        assertThat(position(chaser)).isEqualTo(new PositionReading(x, y));
        assertThat(position(goal)).isEqualTo(new PositionReading(10, 20));
        assertThat(position(dead)).isEqualTo(new PositionReading(1, 1));
        assertThat(position(placeless)).isEqualTo(new PositionReading(2, 2));

        simulation.tick(1);

        assertThat(position(chaser))
                .isEqualTo(new PositionReading(x + (10 - x) * Chase.PACE, y + (20 - y) * Chase.PACE));
    }

    @Test
    void reinforcementsArriveAtEveryPortal() {
        entity(portal(3, 4));
        entity(portal(-1, 2));

        simulation.tick(1);
        simulation.tick(1);

        assertThat(world.entityCount()).isEqualTo(6);
        inspect();
        assertThat(readings.all(PositionReading.class).values())
                .containsExactlyInAnyOrder(
                        new PositionReading(3, 4),
                        new PositionReading(3, 4),
                        new PositionReading(-1, 2),
                        new PositionReading(-1, 2));
    }

    // Welcome runs after Gate's flush: it sees the arrival under its real handle, and records on that handle.
    @Test
    void aFlushMakesEntitiesVisibleToTheLaterSystemsOfTheTick() {
        entity(portal(3, 4));
        var welcome = injector.getInstance(Welcome.class);

        engine.systems(Arrival.class).tick(1);

        assertThat(welcome.greeted()).hasSize(1);
        var arrival = welcome.greeted().getFirst();
        assertThat(arrival).isPositive();
        assertThat(world.entityCount()).isEqualTo(2);
        assertThat(position(arrival)).isEqualTo(new PositionReading(3, 4));
        assertThat(points(arrival)).isEqualTo(Welcome.POINTS);
        assertThat(world.has(arrival, Enemy.class)).isTrue();
    }

    @Test
    void withoutAFlushEntitiesAppearAfterTheTick() {
        entity(portal(3, 4));
        var welcome = injector.getInstance(Welcome.class);
        var late = engine.systems(LateArrival.class);

        late.tick(1);

        assertThat(welcome.greeted()).isEmpty();
        assertThat(world.entityCount()).isEqualTo(2);
        inspect();
        var arrival = readings.all(PositionReading.class).keySet().iterator().next();
        assertThat(position(arrival)).isEqualTo(new PositionReading(3, 4));
        assertThat(healths.has(arrival)).isFalse();

        late.tick(1);

        assertThat(welcome.greeted()).containsExactly(arrival);
        assertThat(world.entityCount()).isEqualTo(3);
        assertThat(points(arrival)).isEqualTo(Welcome.POINTS);
        assertThat(world.has(arrival, Enemy.class)).isTrue();
    }

    // settle records an arrival and flushes, wear writes and records, strike records and throws.
    @Test
    void aThrowingSystemDiscardsWhatWasRecordedSinceTheFlush() {
        var portal = entity(portal(3, 4));
        var worn = spawn(5);
        var saboteur = injector.getInstance(Saboteur.class);
        var faulty = engine.systems(Faulty.class);
        saboteur.arm(true);

        assertThatThrownBy(() -> faulty.tick(1)).isInstanceOf(Sabotage.class).hasMessage("sabotage");

        // The flushed arrival stays, the written health stays, wear's and strike's records are dropped.
        assertThat(world.entityCount()).isEqualTo(3);
        assertThat(arrivals(portal, worn)).containsExactly(new PositionReading(3, 4));
        assertThat(world.isAlive(worn)).isTrue();
        assertThat(points(worn)).isEqualTo(4);
        assertThat(world.has(worn, Enemy.class)).isFalse();

        saboteur.arm(false);
        faulty.tick(1);

        assertThat(world.entityCount()).isEqualTo(5);
        assertThat(arrivals(portal, worn)).containsExactly(new PositionReading(3, 4), new PositionReading(3, 4));
        assertThat(points(worn)).isEqualTo(3);
        assertThat(world.has(worn, Enemy.class)).isTrue();
    }

    @Test
    void aProvisionalHandleKeptInAComponentIsStaleOnTheNextTick() {
        var scout = entity(target(0L));
        var victim = world.create();
        var scouting = engine.systems(Scouting.class);

        scouting.tick(1);

        assertThat(world.entityCount()).isEqualTo(3);
        var provisional = targetOf(scout);
        assertThat(provisional).isNegative();
        assertThatThrownBy(() -> scouting.tick(1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Provisional handle " + provisional
                        + " is stale: it is valid only until its buffer is applied or discarded");
        assertThatThrownBy(() -> world.isAlive(provisional)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> positions.has(provisional)).isInstanceOf(IllegalArgumentException.class);
        assertThat(world.entityCount()).isEqualTo(3);

        targets.write(scout, target(victim));
        scouting.tick(1);

        assertThat(world.isAlive(victim)).isFalse();
        assertThat(world.entityCount()).isEqualTo(2);
    }

    private void assertRespawned(long entity) {
        assertThat(entity).isPositive();
        assertThat(position(entity)).isEqualTo(new PositionReading(0, 0));
        assertThat(world.has(entity, Enemy.class)).isTrue();
    }

    // The positions of the entities other than the given ones: the arrivals.
    private List<PositionReading> arrivals(long... others) {
        inspect();
        var all = readings.all(PositionReading.class);
        for (var other : others) {
            all.remove(other);
        }
        return List.copyOf(all.values());
    }

    private Map<Long, Integer> healthsRead() {
        inspect();
        return readings.all(HealthReading.class).entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey, entry -> entry.getValue().points()));
    }

    private void inspect() {
        readings.clear();
        engine.systems(Inspect.class).tick(0);
    }

    private long spawn(int points) {
        var entity = world.create();
        var health = new Health();
        health.points = points;
        healths.add(entity, health);
        return entity;
    }

    private long spawn(int points, float x, float y) {
        var entity = spawn(points);
        positions.add(entity, new Spot(x, y));
        return entity;
    }

    private long entity(Object... components) {
        var entity = world.create();
        for (var component : components) {
            world.add(entity, component);
        }
        return entity;
    }

    private int points(long entity) {
        var health = new Health();
        healths.read(entity, health);
        return health.points;
    }

    private PositionReading position(long entity) {
        var position = world.newValue(Position.class);
        positions.read(entity, position);
        return new PositionReading(position.x(), position.y());
    }

    private Target target(long entity) {
        var target = new Target();
        target.entity = entity;
        return target;
    }

    private long targetOf(long entity) {
        var target = new Target();
        targets.read(entity, target);
        return target.entity;
    }

    private Portal portal(float x, float y) {
        var portal = world.newValue(Portal.class);
        portal.x(x);
        portal.y(y);
        return portal;
    }
}
