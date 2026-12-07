package be.imgn.ecs.internal;

import static be.imgn.ecs.internal.Fixtures.id;
import static be.imgn.ecs.internal.Fixtures.position;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Cursor;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Query;
import be.imgn.ecs.components.Enemy;
import be.imgn.ecs.components.EnemyImpl;
import be.imgn.ecs.components.Frozen;
import be.imgn.ecs.components.FrozenStore;
import be.imgn.ecs.components.Health;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionStore;
import be.imgn.ecs.components.Velocity;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.systems.Contribution;
import be.imgn.ecs.systems.QuerySystem;
import be.imgn.ecs.systems.Simulation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/// Aspects of systems and `Query` parameters through ticks, and what a tick refuses of world queries and cursors.
class QueryTickTest {

    private static final String SIMULATION = Simulation.class.getName();
    private static final String[] NONE = {};
    private static final SystemInfo SINGLE = info("a.A", false, Velocity.class);

    private final WorldImpl world = Fixtures.world();

    private EngineImpl engine(List<SystemInfo> infos, Function<EngineContext, GeneratedSystem[]> systems) {
        return new EngineImpl(
                world,
                new LinkedHashSet<>(List.of(new Contribution(infos, systems))),
                Set.of(),
                Set.of(),
                EngineConfig.defaults());
    }

    private static String[] names(Class<?>... components) {
        return Arrays.stream(components).map(Class::getName).toArray(String[]::new);
    }

    private static SystemInfo info(String host, boolean flush, Class<?>... all) {
        return new SystemInfo(host, "run", 0, SIMULATION, flush).withAspect(names(all), NONE, NONE);
    }

    private static Query query(EngineContext context, SystemInfo info, Class<?>... all) {
        return context.query(info, names(all), NONE, NONE);
    }

    // A system running once per entity with Velocity, whose query matches Frozen.
    private QuerySystem single(EngineContext context) {
        return new QuerySystem(SINGLE, query(context, SINGLE, Frozen.class));
    }

    private long entity(Object... components) {
        var entity = world.create();
        for (var component : components) {
            world.add(entity, component);
        }
        return entity;
    }

    @Test
    void systemsMatchTheirAspectOnTablesCreatedBeforeAndAfterBuild() {
        var matched = entity(position(world, 0, 0), new Health());
        var alternative = entity(position(world, 0, 0), new EnemyImpl());
        entity(position(world, 0, 0));
        entity(position(world, 0, 0), new Health(), new Frozen());
        var visited = new ArrayList<Long>();
        var info = new SystemInfo("a.A", "run", 0, SIMULATION, false, names(Position.class))
                .withAspect(names(Position.class), names(Frozen.class), names(Health.class, Enemy.class));
        var engine = engine(List.of(info), context -> {
            var system = new QuerySystem(info, query(context, info, Frozen.class));
            system.body((entity, query) -> visited.add(entity));
            return new GeneratedSystem[] {system};
        });
        var after = entity(position(world, 0, 0), new EnemyImpl(), world.newValue(Velocity.class));
        entity(position(world, 0, 0), new EnemyImpl(), new Frozen());

        engine.systems(Simulation.class).tick(1f);

        assertThat(visited).containsExactlyInAnyOrder(matched, alternative, after);
    }

    @Test
    void buildFailsOnAnAspectComponentWithoutDescriptor() {
        var missing = new SystemInfo("a.A", "run", 0, SIMULATION, false, names(Position.class))
                .withAspect(names(Position.class), NONE, new String[] {"a.Missing"});
        assertThatThrownBy(() -> engine(List.of(missing), context -> new GeneratedSystem[] {
                    new QuerySystem(missing, query(context, info("a.A", false), Frozen.class))
                }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System a.A#run uses component a.Missing, which has no descriptor: compile it with"
                        + " ecs-processor");
        var positioned = info("a.A", false, Position.class);
        assertThatThrownBy(() -> engine(List.of(positioned), context -> new GeneratedSystem[] {
                    new QuerySystem(
                            positioned,
                            context.query(info("a.A", false), names(Frozen.class), new String[] {"b.Missing"}, NONE))
                }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System a.A#run uses component b.Missing, which has no descriptor: compile it with"
                        + " ecs-processor");
    }

    @Test
    void buildFailsOnAnOptionalComponentWithoutDescriptor() {
        // A @Nullable component parameter is among the components but not in the aspect's all.
        var optional = new SystemInfo("a.A", "run", 0, SIMULATION, false, Position.class.getName(), "a.Missing")
                .withAspect(names(Position.class), NONE, NONE);
        assertThatThrownBy(() -> engine(List.of(optional), context -> new GeneratedSystem[] {
                    new QuerySystem(optional, query(context, info("a.A", false), Frozen.class))
                }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System a.A#run uses component a.Missing, which has no descriptor: compile it with"
                        + " ecs-processor");
    }

    @Test
    void parameterQueriesNeedARequirementAndAreBuiltOnlyAtBuild() {
        var contexts = new ArrayList<EngineContext>();
        engine(List.of(), context -> {
            contexts.add(context);
            assertThatThrownBy(() -> context.query(info("a.A", false), NONE, names(Frozen.class), NONE))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("needs a requirement");
            assertThatThrownBy(() -> context.query(info("a.A", false), names(Frozen.class), names(Frozen.class), NONE))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("can never match");
            return new GeneratedSystem[0];
        });

        assertThatThrownBy(() -> query(contexts.getFirst(), info("a.A", false), Frozen.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Queries are created only while the engine is built");
    }

    @Test
    void aQueryParameterWorksDuringItsRun() {
        var frozen = entity(new Frozen());
        var also = entity(new Frozen(), new Health());
        var outside = entity(new Health());
        entity(world.newValue(Velocity.class));
        var counts = new ArrayList<Integer>();
        var seen = new ArrayList<Long>();
        var engine = engine(List.of(SINGLE), context -> {
            var system = single(context);
            system.body((entity, query) -> {
                counts.add(query.count());
                assertThat(query.contains(frozen)).isTrue();
                assertThat(query.contains(outside)).isFalse();
                assertThatThrownBy(query::newCursor)
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessageContaining("pooled cursors only");
                for (var cursor = query.cursor(); cursor.next(); ) {
                    seen.add(cursor.entity());
                }
            });
            return new GeneratedSystem[] {system};
        });

        engine.systems(Simulation.class).tick(1f);

        assertThat(counts).containsExactly(2);
        assertThat(seen).containsExactly(frozen, also);
        assertThat(world.openCursors()).isZero();
    }

    @Test
    void aRetainedQueryParameterIsRefusedOutsideItsRun() {
        entity(world.newValue(Velocity.class));
        var entity = entity(new Frozen());
        var retained = new ArrayList<Query>();
        var engine = engine(List.of(SINGLE), context -> {
            var system = single(context);
            system.body((driver, query) -> retained.add(query));
            return new GeneratedSystem[] {system};
        });
        engine.systems(Simulation.class).tick(1f);
        var query = retained.getFirst();

        assertThat(List.of(
                        catchThrowable(query::count),
                        catchThrowable(() -> query.contains(entity)),
                        catchThrowable(query::cursor)))
                .allSatisfy(thrown -> assertThat(thrown)
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessage("A Query parameter is usable only while its system runs"));
    }

    @Test
    void aQueryParameterIsRefusedAfterItsSystemThrew() {
        entity(world.newValue(Velocity.class));
        entity(new Frozen());
        var retained = new ArrayList<Query>();
        var cursors = new ArrayList<Cursor>();
        var systems = new ArrayList<QuerySystem>();
        var engine = engine(List.of(SINGLE), context -> {
            var system = single(context);
            systems.add(system);
            system.body((driver, query) -> {
                retained.add(query);
                // Two of the pool's four cursors left in use when the call throws.
                query.cursor();
                var cursor = query.cursor();
                cursor.next();
                cursors.add(cursor);
                throw new IllegalStateException("boom");
            });
            return new GeneratedSystem[] {system};
        });

        assertThatThrownBy(() -> engine.systems(Simulation.class).tick(1f)).hasMessage("boom");
        assertThatThrownBy(retained.getFirst()::count)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("A Query parameter is usable only while its system runs");
        // A cursor kept past the run cannot enter another table.
        var cursor = cursors.getFirst();
        assertThatThrownBy(cursor::next)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("A Query parameter is usable only while its system runs");

        // The end of the failed run reset the pool: the next tick takes all four cursors.
        var taken = new ArrayList<Cursor>();
        systems.getFirst().body((driver, query) -> {
            for (var i = 0; i < 4; i++) {
                taken.add(query.cursor());
            }
        });
        engine.systems(Simulation.class).tick(1f);
        assertThat(taken).hasSize(4).doesNotHaveDuplicates();
    }

    @Test
    void thePoolIsResetAfterEachCall() {
        for (var i = 0; i < 10; i++) {
            entity(world.newValue(Velocity.class));
        }
        entity(new Frozen());
        entity(new Frozen(), new Health());
        var calls = new ArrayList<Long>();
        var engine = engine(List.of(SINGLE), context -> {
            var system = single(context);
            system.body((driver, query) -> {
                // Two cursors left open each call, never returned: the reset after the call takes them back.
                var first = query.cursor();
                first.next();
                for (var cursor = query.cursor(); cursor.next(); ) {
                    break;
                }
                calls.add(driver);
            });
            return new GeneratedSystem[] {system};
        });

        for (var tick = 0; tick < 3; tick++) {
            engine.systems(Simulation.class).tick(1f);
        }

        assertThat(calls).hasSize(30);
    }

    @Test
    void thePoolDepthLimitsCursorsWithinOneCall() {
        entity(world.newValue(Velocity.class));
        entity(new Frozen());
        var engine = engine(List.of(SINGLE), context -> {
            var system = single(context);
            system.body((driver, query) -> {
                for (var i = 0; i < 4; i++) {
                    query.cursor();
                }
                query.cursor();
            });
            return new GeneratedSystem[] {system};
        });

        assertThatThrownBy(() -> engine.systems(Simulation.class).tick(1f))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("4 pooled cursors are all in use");
    }

    @Test
    void nestedPooledLoopsInASystem() {
        entity(world.newValue(Velocity.class));
        var first = entity(new Frozen());
        var second = entity(new Frozen(), new Health());
        var pairs = new ArrayList<List<Long>>();
        var engine = engine(List.of(SINGLE), context -> {
            var system = single(context);
            system.body((driver, query) -> {
                for (var a = query.cursor(); a.next(); ) {
                    for (var b = query.cursor(); b.next(); ) {
                        pairs.add(List.of(a.entity(), b.entity()));
                    }
                }
            });
            return new GeneratedSystem[] {system};
        });

        engine.systems(Simulation.class).tick(1f);

        assertThat(pairs)
                .containsExactly(
                        List.of(first, first), List.of(first, second), List.of(second, first), List.of(second, second));
    }

    @Test
    void aTickIsRefusedWhileACursorIsOpen() {
        entity(new Frozen());
        var group = engine(List.of(), context -> new GeneratedSystem[0]).systems(Simulation.class);
        var query = world.query(Aspect.with(Frozen.class));

        var cursor = query.cursor();
        assertThatThrownBy(() -> group.tick(-1f)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> group.tick(1f))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("A cursor opened between ticks is open: close it before ticking");
        cursor.close();
        group.tick(1f);

        var dedicated = query.newCursor();
        assertThat(dedicated.next()).isTrue();
        assertThatThrownBy(() -> group.tick(1f)).isInstanceOf(IllegalStateException.class);
        dedicated.close();
        group.tick(1f);
    }

    @Test
    void worldQueriesAndCommandsAreRefusedDuringATick() {
        entity(world.newValue(Velocity.class));
        var frozen = entity(new Frozen());
        var worldQuery = world.query(Aspect.with(Frozen.class));
        var dedicated = worldQuery.newCursor();
        var thrown = new ArrayList<Throwable>();
        var engine = engine(List.of(SINGLE), context -> {
            var system = single(context);
            system.body((driver, query) -> thrown.addAll(List.of(
                    catchThrowable(() -> world.query(Aspect.with(Frozen.class))),
                    catchThrowable(world::commands),
                    catchThrowable(worldQuery::count),
                    catchThrowable(() -> worldQuery.contains(frozen)),
                    catchThrowable(worldQuery::cursor),
                    catchThrowable(worldQuery::newCursor),
                    catchThrowable(dedicated::next))));
            return new GeneratedSystem[] {system};
        });

        engine.systems(Simulation.class).tick(1f);

        assertThat(thrown).hasSize(7).allSatisfy(t -> assertThat(t).isInstanceOf(IllegalStateException.class));
        assertThat(thrown.get(0))
                .hasMessage("World.query cannot be called during a tick; take the query as a system parameter");
        assertThat(thrown.get(1))
                .hasMessage("World.commands() cannot be called during a tick; take Commands as a system parameter");
        var worldQueryMessage = "A query from World.query cannot be used during a tick; take it as a system parameter";
        assertThat(thrown.subList(2, 7)).allSatisfy(t -> assertThat(t).hasMessage(worldQueryMessage));
        assertThat(world.openCursors()).isZero();
        assertThat(dedicated.next()).isTrue();
        dedicated.close();
    }

    @Test
    void aStoreReadsThroughCursorsAcrossAFlushThatGrowsTheTable() {
        entity(world.newValue(Velocity.class));
        var capacity = 0;
        var seeds = new ArrayList<Long>();
        for (var i = 0; ; i++) {
            var entity = entity(position(world, i, 0), new Frozen());
            seeds.add(entity);
            capacity = world.tableOf(entity).capacity();
            if (seeds.size() == capacity) {
                break;
            }
        }
        var table = world.tableOf(seeds.getFirst());
        var extra = new ArrayList<Long>();
        for (var i = 0; i < capacity; i++) {
            extra.add(entity(position(world, capacity + i, 0)));
        }
        var sumsA = new ArrayList<Float>();
        var sumsB = new ArrayList<Float>();
        var stores = new ArrayList<PositionStore>();
        var infoA = info("a.A", true, Velocity.class);
        var infoB = info("b.B", false, Velocity.class);
        var engine = engine(List.of(infoA, infoB), context -> {
            var commands = context.commands(infoA);
            var positions =
                    new PositionStore(context.stores(), context.componentId(Position.class.getName()), true, commands);
            stores.add(positions);
            var frozenTags =
                    new FrozenStore(context.stores(), context.componentId(Frozen.class.getName()), false, commands);
            var a = new QuerySystem(infoA, query(context, infoA, Position.class, Frozen.class));
            a.body((driver, query) -> {
                sumsA.add(sum(query, positions));
                if (sumsA.size() == 1) {
                    for (var entity : extra) {
                        frozenTags.add(commands, entity);
                    }
                }
            });
            var b = new QuerySystem(infoB, query(context, infoB, Position.class, Frozen.class));
            b.body((driver, query) -> sumsB.add(sum(query, stores.getFirst())));
            return new GeneratedSystem[] {a, b};
        });
        var group = engine.systems(Simulation.class);

        group.tick(1f);
        assertThat(table.capacity()).isGreaterThan(capacity);
        group.tick(1f);

        var small = capacity * (capacity - 1) / 2f;
        var large = 2 * capacity * (2 * capacity - 1) / 2f;
        assertThat(sumsA).containsExactly(small, large);
        assertThat(sumsB).containsExactly(large, large);
        assertThat(id(world, Position.class)).isNotNegative();
    }

    private float sum(Query query, PositionStore positions) {
        var value = world.newValue(Position.class);
        var sum = 0f;
        for (var cursor = query.cursor(); cursor.next(); ) {
            positions.read(cursor, value);
            sum += value.x();
        }
        return sum;
    }
}
