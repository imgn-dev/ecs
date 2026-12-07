package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Commands;
import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.ecs.tests.relations.components.Holder;
import be.imgn.ecs.tests.templates.Logbook;
import be.imgn.ecs.tests.templates.Recipes;
import be.imgn.ecs.tests.templates.Templating;
import be.imgn.ecs.tests.templates.Wave;
import be.imgn.ecs.tests.templates.components.Bow;
import be.imgn.ecs.tests.templates.components.Hull;
import be.imgn.ecs.tests.templates.components.Leash;
import be.imgn.ecs.tests.templates.components.Pin;
import be.imgn.ecs.tests.templates.components.Station;
import be.imgn.ecs.tests.templates.components.Turret;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Templates through generated code: spawning between ticks and in buffers, per-spawn values, change detection and
/// observers of spawned entities, relationships with live and dead targets under each policy, and templates built in a
/// host's constructor before engine build.
class TemplatesTest {

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Logbook logbook = injector.getInstance(Logbook.class);
    private final SystemGroup templating = engine.systems(Templating.class);

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void aSpawnHasExactlyItsTemplatesComponentsAndValuesAndADerivedTemplateLeavesItsBaseAsItWas() {
        var health = new Health();
        health.points = 30;
        var goblin = world.template()
                .with(world.newValue(Position.class))
                .with(world.newValue(Velocity.class))
                .with(health)
                .tag(Enemy.class)
                .build();
        var bow = new Bow();
        bow.damage = 5;
        var archer = goblin.derive().with(bow).build();
        health.points = 99;

        long plain = world.spawn(goblin);
        long armed = world.spawn(archer);

        for (var entity : List.of(plain, armed)) {
            assertThat(world.has(entity, Position.class)).isTrue();
            assertThat(world.has(entity, Velocity.class)).isTrue();
            assertThat(world.has(entity, Enemy.class)).isTrue();
            assertThat(read(Health.class, entity).points).isEqualTo(30);
        }
        assertThat(world.has(plain, Bow.class)).isFalse();
        assertThat(read(Bow.class, armed).damage).isEqualTo(5);
        assertThat(world.spawn(world.template().build())).satisfies(empty -> {
            assertThat(world.isAlive(empty)).isTrue();
            assertThat(world.has(empty, Position.class)).isFalse();
        });
    }

    @Test
    void spawnsInOneBufferResolveInBufferOrderMixedWithCreates() {
        var one = world.template().with(turret(1)).build();
        var two = world.template().with(turret(2)).build();
        logbook.act(call -> {
            call.turrets().add(call.commands(), call.commands().create(), turret(10));
            call.commands().spawn(one);
            call.turrets().add(call.commands(), call.commands().create(), turret(20));
            call.commands().spawn(two);
        });

        templating.tick(1);

        var created = logbook.entries("create ");
        assertThat(created)
                .extracting(entry -> entry.substring(entry.lastIndexOf(' ') + 1))
                .containsExactly("10", "1", "20", "2");
        var entities = created.stream().map(TemplatesTest::entityOf).toList();
        assertThat(entities).doesNotHaveDuplicates().allMatch(world::isAlive);
        assertThat(entities).isSorted();
    }

    @Test
    void worldSpawnThrowsDuringATickFromAnObserverAndWhileACursorIsOpen() {
        var template = world.template().with(turret(1)).build();

        logbook.act(call -> call.world().spawn(template));
        assertThatThrownBy(() -> templating.tick(1)).isInstanceOf(IllegalStateException.class);
        logbook.act(null);

        logbook.turret(nested -> nested.spawn(template));
        assertThatThrownBy(() -> world.spawn(template)).isInstanceOf(IllegalStateException.class);
        logbook.turret(null);

        var count = world.entityCount();
        try (var cursor = world.query(Aspect.with(Turret.class)).cursor()) {
            assertThatThrownBy(() -> world.spawn(template)).isInstanceOf(IllegalStateException.class);
            assertThat(cursor).isNotNull();
        }
        assertThat(world.entityCount()).isEqualTo(count);
    }

    @Test
    void withRefusesAProvisionalHandleInAnAccessorReferenceAndKeepsTheBuilderAsItWas() {
        long provisional;
        try (var cursor = world.query(Aspect.with(Turret.class)).cursor()) {
            provisional = world.commands().create();
            assertThat(cursor).isNotNull();
        }
        var owner = world.create();
        var kept = world.newValue(Holder.class);
        kept.holder(owner);
        var refused = world.newValue(Holder.class);
        refused.holder(provisional);
        var builder = world.template().with(kept);

        assertThatThrownBy(() -> builder.with(refused))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("provisional handle");
        assertThat(read(Holder.class, world.spawn(builder.build())).holder()).isEqualTo(owner);
    }

    @Test
    void aSpawnIntoTheWorldsCommandsIsAppliedWhenTheLastCursorCloses() {
        var template = world.template().with(turret(1)).build();
        var count = world.entityCount();
        var query = world.query(Aspect.with(Turret.class));

        try (var outer = query.cursor()) {
            try (var inner = query.newCursor()) {
                world.commands().spawn(template);
                assertThat(inner.next()).isFalse();
            }
            assertThat(world.entityCount()).isEqualTo(count);
            assertThat(outer.next()).isFalse();
        }

        assertThat(world.entityCount()).isEqualTo(count + 1);
        assertThat(query.count()).isEqualTo(1);
    }

    @Test
    void aSpawnIntoABufferWhoseOwnerIsNotRunningThrowsAndRecordsNothing() {
        var template = world.template().with(turret(1)).build();
        var kept = new ArrayList<Commands>();
        logbook.act(call -> kept.add(call.commands()));
        templating.tick(1);
        logbook.act(null);
        var count = world.entityCount();

        assertThatThrownBy(() -> kept.getFirst().spawn(template)).isInstanceOf(IllegalStateException.class);
        logbook.follow(call -> kept.getFirst().spawn(template));
        assertThatThrownBy(() -> templating.tick(1)).isInstanceOf(IllegalStateException.class);
        logbook.follow(null);
        assertThatThrownBy(() -> world.commands().spawn(template)).isInstanceOf(IllegalStateException.class);
        templating.tick(1);

        assertThat(world.entityCount()).isEqualTo(count);
        assertThat(logbook.entries("create ")).isEmpty();
    }

    @Test
    void aRecipeInASystemOverwritesInTheSpawnsRoundAndItsObserversSeeTheOverwrittenValues() {
        var recipes = injector.getInstance(Recipes.class);
        logbook.act(call -> recipes.turret(call.commands(), call.stations(), 3f));
        templating.tick(1);
        logbook.act(null);

        var entity = entityOf(logbook.entries("create ").getFirst());
        assertThat(logbook.entries())
                .containsExactly(
                        "create " + entity + " 5", "add Turret " + entity + " 5", "add Station " + entity + " 3.0");
        assertThat(read(Station.class, entity).x()).isEqualTo(3f);
        logbook.clear();

        templating.tick(1);
        assertThat(logbook.entries()).containsExactly("added " + entity + " 5", "changed " + entity + " 3.0");
        logbook.clear();

        templating.tick(1);
        assertThat(logbook.entries()).isEmpty();
    }

    @Test
    void aRecipeIntoTheWorldsCommandsRunsItsObserversAtTheLastCloseWithTheOverwrittenValues() {
        var recipes = injector.getInstance(Recipes.class);
        var stations = world.store(Station.class);

        try (var cursor = world.query(Aspect.with(Turret.class)).cursor()) {
            assertThat(cursor).isNotNull();
            recipes.turret(world.commands(), stations, 4f);
            assertThat(logbook.entries()).isEmpty();
        }

        var entity = entityOf(logbook.entries("create ").getFirst());
        assertThat(logbook.entries())
                .containsExactly(
                        "create " + entity + " 5", "add Turret " + entity + " 5", "add Station " + entity + " 4.0");
    }

    @Test
    void aRecipeBetweenTicksRunsItsObserversWithTheTemplatesValuesAndItsOverwriteOnlyStampsChanged() {
        var recipes = injector.getInstance(Recipes.class);
        var stations = world.store(Station.class);

        var entity = recipes.turret(world, stations, 3f);

        assertThat(logbook.entries())
                .containsExactly(
                        "create " + entity + " 5", "add Turret " + entity + " 5", "add Station " + entity + " 0.0");
        assertThat(read(Station.class, entity).x()).isEqualTo(3f);
        logbook.clear();
        templating.tick(1);
        assertThat(logbook.entries()).containsExactly("added " + entity + " 5", "changed " + entity + " 3.0");
        logbook.clear();

        var station = world.newValue(Station.class);
        station.x(4f);
        stations.add(entity, station);
        assertThat(logbook.entries()).isEmpty();
        templating.tick(1);

        assertThat(logbook.entries()).containsExactly("changed " + entity + " 4.0");
    }

    @Test
    void anAddedSystemOnATrackedTagOfTheTemplateSeesEachSpawnOnceAndGivesItATurretUnderIt() {
        var hull = world.template().tag(Hull.class).build();
        long first = world.spawn(hull);
        long second = world.spawn(hull);

        templating.tick(1);
        templating.tick(1);

        var parents = world.relationStore(ChildOf.class);
        for (var carrier : List.of(first, second)) {
            long turret = parents.firstSource(carrier);
            assertThat(turret).isNotZero();
            assertThat(parents.nextSource(turret)).isZero();
            assertThat(read(Turret.class, turret).ammo).isEqualTo(12);
            assertThat(read(ChildOf.class, turret).parent).isEqualTo(carrier);
        }
        assertThat(world.query(Aspect.with(Turret.class)).count()).isEqualTo(2);
    }

    @Test
    void aTemplatesLiveTargetLinksEachSpawnAndItsPolicyActsWhenTheTargetIsDestroyed() {
        long ship = world.create();
        var children = world.template().with(childOf(ship)).with(turret(1)).build();
        var leashed = world.template().with(leash(ship)).with(turret(2)).build();
        var pinned = world.template().with(pin(ship)).with(turret(3)).build();
        var child = List.of(world.spawn(children), world.spawn(children));
        var leash = List.of(world.spawn(leashed), world.spawn(leashed));
        var pin = List.of(world.spawn(pinned), world.spawn(pinned));

        assertThat(sources(ChildOf.class, ship)).containsExactlyInAnyOrderElementsOf(child);
        assertThat(sources(Leash.class, ship)).containsExactlyInAnyOrderElementsOf(leash);
        assertThat(sources(Pin.class, ship)).containsExactlyInAnyOrderElementsOf(pin);

        world.destroy(ship);

        assertThat(child).noneMatch(world::isAlive);
        assertThat(leash).allMatch(world::isAlive).noneMatch(entity -> world.has(entity, Leash.class));
        assertThat(pin).allMatch(world::isAlive).allMatch(entity -> read(Pin.class, entity).target == ship);
    }

    @Test
    void worldSpawnWithATargetThatDiedAfterBuildThrowsForEveryPolicyAndChangesNothing() {
        long ship = world.create();
        var templates = List.of(
                world.template().with(childOf(ship)).with(turret(1)).build(),
                world.template().with(leash(ship)).with(turret(2)).build(),
                world.template().with(pin(ship)).with(turret(3)).build());
        world.destroy(ship);
        var count = world.entityCount();

        for (var template : templates) {
            assertThatThrownBy(() -> world.spawn(template)).isInstanceOf(IllegalArgumentException.class);
        }

        assertThat(world.entityCount()).isEqualTo(count);
        assertThat(logbook.entries()).isEmpty();
    }

    @Test
    void aBufferedSpawnWithADeadRemoveTargetHasNoRelationshipButItsOtherComponentsEventsAndStamps() {
        long ship = world.create();
        var template = world.template().with(leash(ship)).with(turret(2)).build();
        world.destroy(ship);
        logbook.act(call -> call.commands().spawn(template));
        templating.tick(1);
        logbook.act(null);

        var entity = entityOf(logbook.entries("create ").getFirst());
        assertThat(world.isAlive(entity)).isTrue();
        assertThat(world.has(entity, Leash.class)).isFalse();
        assertThat(read(Turret.class, entity).ammo).isEqualTo(2);
        assertThat(logbook.entries()).containsExactly("create " + entity + " 2", "add Turret " + entity + " 2");
        logbook.clear();
        templating.tick(1);
        assertThat(logbook.entries()).containsExactly("added " + entity + " 2");
    }

    @Test
    void aBufferedSpawnWithADeadDestroySourceTargetIsDestroyedInItsRoundAndTheRecipesLaterAddIsSkipped() {
        long ship = world.create();
        var template = world.template().with(childOf(ship)).with(turret(4)).build();
        world.destroy(ship);
        var count = world.entityCount();
        var station = world.newValue(Station.class);
        station.x(9f);
        logbook.act(call -> {
            long entity = call.commands().spawn(template);
            call.stations().add(call.commands(), entity, station);
        });
        templating.tick(1);
        logbook.act(null);

        var entity = entityOf(logbook.entries("destroy ").getFirst());
        assertThat(world.isAlive(entity)).isFalse();
        assertThat(world.entityCount()).isEqualTo(count);
        assertThat(logbook.entries()).containsExactly("remove Turret " + entity + " 4", "destroy " + entity);
        templating.tick(1);
        assertThat(logbook.entries()).hasSize(2);
    }

    @Test
    void aBufferedSpawnWithADeadNoneTargetStoresItsRelationshipUnlinkedWithItsEventsAndStamps() {
        long ship = world.create();
        var template = world.template().with(pin(ship)).with(turret(6)).build();
        world.destroy(ship);
        logbook.act(call -> call.commands().spawn(template));
        templating.tick(1);
        logbook.act(null);

        var entity = entityOf(logbook.entries("create ").getFirst());
        assertThat(world.isAlive(entity)).isTrue();
        assertThat(read(Pin.class, entity).target).isEqualTo(ship);
        assertThat(logbook.entries())
                .containsExactly(
                        "create " + entity + " 6", "add Turret " + entity + " 6", "add Pin " + entity + " " + ship);
        long reused = world.create();
        assertThat(sources(Pin.class, reused)).isEmpty();
        logbook.clear();
        templating.tick(1);
        assertThat(logbook.entries()).containsExactly("added " + entity + " 6");
    }

    @Test
    void templatesBuiltInAHostsConstructorSpawnFromSystemsAndTheirTrackedComponentsCarryTheirStamps() {
        var waves = engine.systems(Wave.class);
        var count = world.entityCount();

        waves.tick(5);
        assertThat(world.entityCount()).isEqualTo(count + 10);
        assertThat(logbook.entries()).isEmpty();
        waves.tick(1);

        var enlisted = logbook.entries("enlisted ");
        assertThat(enlisted).hasSize(10);
        assertThat(enlisted)
                .extracting(entry -> entry.substring(entry.lastIndexOf(' ') + 1))
                .containsExactlyInAnyOrder("0.0", "2.0", "4.0", "6.0", "8.0", "10.0", "12.0", "14.0", "16.0", "18.0");
        assertThat(logbook.entries("health ")).hasSize(10).allMatch(entry -> entry.endsWith(" 30"));
        logbook.clear();
        waves.tick(1);
        assertThat(logbook.entries()).isEmpty();
    }

    // Returns the sources of a relationship's target, in list order.
    private List<Long> sources(Class<?> relationship, long target) {
        var store = world.relationStore(relationship);
        var sources = new ArrayList<Long>();
        for (long source = store.firstSource(target); source != 0L; source = store.nextSource(source)) {
            sources.add(source);
        }
        return sources;
    }

    private <C> C read(Class<C> component, long entity) {
        var value = world.newValue(component);
        world.store(component).read(entity, value);
        return value;
    }

    // Reads the entity handle of a logbook entry: the word after the event, and after the component for an add or a
    // removal.
    private static long entityOf(String entry) {
        var event = entry.indexOf(' ');
        var start =
                (entry.startsWith("add ") || entry.startsWith("remove ") ? entry.indexOf(' ', event + 1) : event) + 1;
        var end = entry.indexOf(' ', start);
        return Long.parseLong(end < 0 ? entry.substring(start) : entry.substring(start, end));
    }

    private static Turret turret(int ammo) {
        var turret = new Turret();
        turret.ammo = ammo;
        return turret;
    }

    private static ChildOf childOf(long parent) {
        var value = new ChildOf();
        value.parent = parent;
        return value;
    }

    private static Leash leash(long target) {
        var value = new Leash();
        value.target = target;
        return value;
    }

    private static Pin pin(long target) {
        var value = new Pin();
        value.target = target;
        return value;
    }
}
