package be.imgn.ecs.internal;

import static be.imgn.ecs.internal.Fixtures.health;
import static be.imgn.ecs.internal.Fixtures.points;
import static be.imgn.ecs.internal.Fixtures.position;
import static be.imgn.ecs.internal.Fixtures.x;
import static be.imgn.ecs.internal.Fixtures.y;
import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.$PostRender$$Phase;
import be.imgn.ecs.$PostUpdate$$Phase;
import be.imgn.ecs.$PreRender$$Phase;
import be.imgn.ecs.$PreUpdate$$Phase;
import be.imgn.ecs.Aspect;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Template;
import be.imgn.ecs.Update;
import be.imgn.ecs.components.Bond;
import be.imgn.ecs.components.Enemy;
import be.imgn.ecs.components.EnemyDescriptor;
import be.imgn.ecs.components.FrozenDescriptor;
import be.imgn.ecs.components.Grudge;
import be.imgn.ecs.components.Health;
import be.imgn.ecs.components.HealthDescriptor;
import be.imgn.ecs.components.Leash;
import be.imgn.ecs.components.Link;
import be.imgn.ecs.components.LinkDescriptor;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionDescriptor;
import be.imgn.ecs.components.Ref;
import be.imgn.ecs.components.RefDescriptor;
import be.imgn.ecs.components.Velocity;
import be.imgn.ecs.components.VelocityDescriptor;
import be.imgn.ecs.spi.EventBatch;
import be.imgn.ecs.spi.GeneratedObserver;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.ObserverEvent;
import be.imgn.ecs.spi.ObserverInfo;
import be.imgn.ecs.spi.PhaseDescriptor;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.Table;
import be.imgn.ecs.systems.ScriptedSystem;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/// Templates: building, the one-row and target tables, spawning between ticks and at a flush, spawn runs, dead
/// targets, and the argument and state checks, with hand-written descriptors.
class TemplatesTest {

    private static final String HOST = "test.Host";
    private static final Set<PhaseDescriptor> SHIPPED = Set.of(
            new $PreUpdate$$Phase(), new $PostUpdate$$Phase(), new $PreRender$$Phase(), new $PostRender$$Phase());

    private final WorldImpl world = world();
    private final List<String> log = new ArrayList<>();

    private static WorldImpl world() {
        return WorldImplTest.world(
                new PositionDescriptor(),
                new VelocityDescriptor(),
                new HealthDescriptor(),
                new EnemyDescriptor(),
                new FrozenDescriptor(),
                LinkDescriptor.leash(),
                LinkDescriptor.bond(),
                LinkDescriptor.grudge(),
                new RefDescriptor());
    }

    // --- Fixtures ---

    private static int id(WorldImpl world, Class<?> component) {
        return world.componentId(component.getName());
    }

    private int id(Class<?> component) {
        return id(world, component);
    }

    private static <L extends Link> L link(L link, long target) {
        link.target = target;
        return link;
    }

    private static Ref ref(long owner) {
        var ref = new Ref();
        ref.owner = owner;
        return ref;
    }

    private static TemplateState state(Template template) {
        return ApiAccess.templates().state(template);
    }

    private static CommandBuffer buffer(WorldImpl world) {
        var buffer = CommandBuffer.newBuffer(world);
        buffer.recording(true);
        return buffer;
    }

    private CommandBuffer buffer() {
        return buffer(world);
    }

    private static void flush(WorldImpl world, CommandBuffer buffer) {
        buffer.recording(false);
        world.flusher().flush(new CommandBuffer[] {buffer}, 0, 1);
    }

    private void flush(CommandBuffer buffer) {
        flush(world, buffer);
    }

    // Records an add the way a generated store does: copied into the buffer's row.
    private static void recordAdd(WorldImpl world, CommandBuffer buffer, long entity, Object value) {
        var component = world.valueType(value).id();
        var table = buffer.recordAdd(entity, component);
        world.descriptors()[component].copyIn(value, table, table.column(component), table.size() - 1);
    }

    private void recordAdd(CommandBuffer buffer, long entity, Object value) {
        recordAdd(world, buffer, entity, value);
    }

    // An activation target: the handle of a standalone system that does nothing.
    private static SystemView<Object> toggle(WorldImpl world) {
        var system = new GeneratedSystem(new SystemInfo(HOST, "idle", 0, null), new Object()) {
            @Override
            public void run(float delta) {}
        };
        return new SystemView<>(
                new SystemEntry(world, system, null, new boolean[] {true}, 0, Optional.empty()), new Object());
    }

    private static List<Long> sources(WorldImpl world, Class<?> relation, long target) {
        var sources = new ArrayList<Long>();
        var id = id(world, relation);
        for (var source = world.firstSource(id, target); source != 0L; source = world.nextSource(id, source)) {
            sources.add(source);
        }
        return sources;
    }

    private static long target(WorldImpl world, long entity, Class<?> relation) {
        return world.target(world.tableOf(entity), world.rowOf(entity), id(world, relation));
    }

    // The number of cached transitions of every table of the world.
    private int transitions() {
        var count = 0;
        for (var t = 0; t < world.tables().count(); t++) {
            var table = world.tables().get(t);
            for (var c = 0; c < world.componentCount(); c++) {
                count += (table.addTarget(c) >= 0 ? 1 : 0) + (table.removeTarget(c) >= 0 ? 1 : 0);
            }
        }
        return count;
    }

    private static int addedStamp(WorldImpl world, long entity, Class<?> component) {
        return requireNonNull(world.tableOf(entity).addedStamps(id(world, component)))[world.rowOf(entity)];
    }

    private static int changedStamp(WorldImpl world, long entity, Class<?> component) {
        return requireNonNull(world.tableOf(entity).changedStamps(id(world, component)))[world.rowOf(entity)];
    }

    /// Builds an engine whose only members log the events: creations, and the additions of Health, Position and
    /// Leash.
    private static EngineImpl observed(WorldImpl world, List<String> log) {
        return observed(world, log, false);
    }

    /// Builds the same engine, with, when asked, observers logging the removals of Health, with the captured points,
    /// and of Leash.
    private static EngineImpl observed(WorldImpl world, List<String> log, boolean removals) {
        var observers = new ArrayList<GeneratedObserver>(List.of(
                new Logger(new ObserverInfo(HOST, "created", 0, ObserverEvent.CREATE, null), log, world),
                logger(world, log, "health", 1, Health.class),
                logger(world, log, "position", 2, Position.class),
                logger(world, log, "leash", 3, Leash.class)));
        if (removals) {
            var health = Health.class.getName();
            var leash = Leash.class.getName();
            observers.add(new Logger(
                    new ObserverInfo(HOST, "healthLost", 4, ObserverEvent.REMOVE, health)
                            .withCaptured(new String[] {health}),
                    log,
                    world));
            observers.add(new Logger(new ObserverInfo(HOST, "leashLost", 5, ObserverEvent.REMOVE, leash), log, world));
        }
        var contribution = new ObserversTest.Hosted(
                observers.stream().map(GeneratedObserver::info).toList(),
                context -> new GeneratedSystem[0],
                context -> observers.toArray(GeneratedObserver[]::new));
        return new EngineImpl(
                world, new LinkedHashSet<>(List.of(contribution)), Set.of(), Set.of(), EngineConfig.defaults());
    }

    private static Logger logger(WorldImpl world, List<String> log, String method, int index, Class<?> component) {
        var name = component.getName();
        return new Logger(new ObserverInfo(HOST, method, index, ObserverEvent.ADD, name, name), log, world);
    }

    private Template goblin() {
        return world.template()
                .with(position(world, 1f, 2f))
                .with(health(30, 3, "goblin"))
                .tag(Enemy.class)
                .build();
    }

    // --- The one-row table and the target ---

    @Test
    void theRowTableHoldsTheBuiltValuesSharingReferencesWithZeroInItsEntityColumn() {
        var title = "goblin";
        var template = world.template().with(health(30, 3, title)).build();

        var row = state(template).row();
        var first = row.column(id(Health.class));
        assertThat(row.size()).isEqualTo(1);
        assertThat(row.entities()[0]).isZero();
        assertThat(row.ints(first + 1)[0]).isEqualTo(30);
        assertThat(row.ints(first)[0]).isEqualTo(3);
        assertThat(row.references(first + 2)[0]).isSameAs(title);
    }

    @Test
    void theTargetIsCreatedAtBuildCachedAndSurvivesTrim() {
        var tables = world.tables().count();

        var template = world.template()
                .with(health(30, 0, ""))
                .with(position(world, 0f, 0f))
                .build();

        assertThat(world.tables().count()).isEqualTo(tables + 1);
        var target = state(template).target();
        assertThat(world.tables().get(target.id())).isSameAs(target);
        world.trim();
        var entity = world.spawn(template);
        assertThat(world.tableOf(entity)).isSameAs(target);
        assertThat(state(world.template()
                                .with(position(world, 0f, 0f))
                                .with(health(1, 0, ""))
                                .build())
                        .target())
                .isSameAs(target);
    }

    @Test
    void templateTablesMatchNoQueryAndAreNeverEnumerated() {
        var before = world.query(Aspect.with(Health.class));
        var template = goblin();
        var after = world.query(Aspect.with(Health.class));

        world.spawn(template);
        world.spawn(template);

        assertThat(before.count()).isEqualTo(2);
        assertThat(after.count()).isEqualTo(2);
        for (var t = 0; t < world.tables().count(); t++) {
            assertThat(world.tables().get(t)).isNotSameAs(state(template).row());
        }
    }

    @Test
    void aLaterTrackingQueryAddsStampColumnsToTheTargetNotTheTemplateAndSpawnsStampRight() {
        var template = goblin();

        var changed = world.query(Aspect.with(Health.class).changed(Health.class));
        var entity = world.spawn(template);

        assertThat(state(template).row().tracksAny()).isFalse();
        assertThat(state(template).target().tracks(id(Health.class))).isTrue();
        assertThat(addedStamp(world, entity, Health.class)).isEqualTo(world.counter());
        assertThat(changedStamp(world, entity, Health.class)).isEqualTo(world.counter());
        var cursor = changed.cursor();
        assertThat(cursor.next()).isTrue();
        assertThat(cursor.entity()).isEqualTo(entity);
        cursor.close();
    }

    @Test
    void spawningWithLiveTargetsLooksUpNoTransitionAndAddsNoTable() {
        var target = world.create();
        var template = world.template()
                .with(link(new Leash(), target))
                .with(position(world, 0f, 0f))
                .build();
        var transitions = transitions();
        var tables = world.tables().count();

        world.spawn(template);
        var buffer = buffer();
        buffer.spawn(template);
        buffer.spawn(template);
        flush(buffer);

        assertThat(transitions()).isEqualTo(transitions);
        assertThat(world.tables().count()).isEqualTo(tables);
        assertThat(sources(world, Leash.class, target)).hasSize(3);
    }

    @Test
    void aRemoveSpawnWithADeadTargetCachesItsTransitionOnce() {
        var target = world.create();
        var template = world.template()
                .with(link(new Leash(), target))
                .with(health(5, 0, ""))
                .build();
        world.destroy(target);
        var transitions = transitions();

        var first = buffer();
        var entity = first.spawn(template);
        flush(first);
        var resolved = first.resolvedHandle(0);
        var afterFirst = transitions();
        var tables = world.tables().count();
        var second = buffer();
        second.spawn(template);
        flush(second);

        assertThat(entity).isNegative();
        assertThat(afterFirst).isEqualTo(transitions + 1);
        assertThat(transitions()).isEqualTo(afterFirst);
        assertThat(world.tables().count()).isEqualTo(tables);
        assertThat(world.has(resolved, Leash.class)).isFalse();
        assertThat(points(world, resolved)).isEqualTo(5);
    }

    // --- Builders ---

    @Test
    void deriveLeavesTheBaseUnchangedAndReplacesOrAddsValues() {
        var base = world.template().with(health(30, 0, "")).tag(Enemy.class).build();

        var derived = base.derive()
                .with(health(50, 0, ""))
                .with(position(world, 4f, 5f))
                .build();

        var plain = world.spawn(base);
        var archer = world.spawn(derived);
        assertThat(points(world, plain)).isEqualTo(30);
        assertThat(world.has(plain, Position.class)).isFalse();
        assertThat(points(world, archer)).isEqualTo(50);
        assertThat(x(world, archer)).isEqualTo(4f);
        assertThat(world.has(archer, Enemy.class)).isTrue();
    }

    @Test
    void theLastValueWinsAndEachBuildIsIndependent() {
        var builder = world.template().with(health(1, 0, "")).with(health(2, 0, ""));
        var first = builder.build();
        var second = builder.with(health(3, 0, "")).build();

        assertThat(points(world, world.spawn(first))).isEqualTo(2);
        assertThat(points(world, world.spawn(second))).isEqualTo(3);
    }

    @Test
    void anEmptyTemplateSpawnsAnEntityWithoutComponents() {
        var empty = world.template().build();

        var entity = world.spawn(empty);

        assertThat(world.isAlive(entity)).isTrue();
        assertThat(world.tableOf(entity)).isSameAs(world.tables().root());
    }

    @Test
    void aTagInstanceThroughWithAddsTheTag() {
        var template = world.template().with(world.newValue(Enemy.class)).build();

        assertThat(world.has(world.spawn(template), Enemy.class)).isTrue();
    }

    @Test
    void tagRefusesDataComponentsRelationshipsAndNonComponents() {
        var builder = world.template();

        assertThatThrownBy(() -> builder.tag(Health.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is a data component")
                .hasMessageContaining("with(world.newValue(Health.class))");
        assertThatThrownBy(() -> builder.tag(Leash.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is a data component");
        assertThatThrownBy(() -> builder.tag(String.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Not a component type");
        assertThatThrownBy(() -> builder.with("text"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Not a component type");
    }

    @Test
    void withRefusesProvisionalReferencesAndDeadTargetsLeavingTheBuilderUnchanged() {
        var owner = world.create();
        var dead = world.create();
        world.destroy(dead);
        var provisional = buffer().create();
        var builder = world.template().with(ref(owner)).with(link(new Leash(), owner));

        assertThatThrownBy(() -> builder.with(ref(provisional)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("provisional handle");
        assertThatThrownBy(() -> builder.with(link(new Leash(), provisional)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("provisional handle");
        assertThatThrownBy(() -> builder.with(link(new Leash(), dead)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not alive");
        assertThatThrownBy(() -> builder.with(link(new Leash(), 0L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not alive");

        var entity = world.spawn(builder.build());
        var table = world.tableOf(entity);
        assertThat(table.longs(table.column(id(Ref.class)))[world.rowOf(entity)])
                .isEqualTo(owner);
        assertThat(target(world, entity, Leash.class)).isEqualTo(owner);
    }

    @Test
    void buildRefusesARelationshipTargetThatDiedSinceWithCreatingNoTable() {
        var ship = world.create();
        var base = world.template()
                .with(link(new Leash(), ship))
                .with(health(1, 0, ""))
                .build();
        var kept = world.template().with(link(new Bond(), ship)).with(world.newValue(Velocity.class));
        world.destroy(ship);
        var tables = world.tables().count();

        var derived = base.derive().with(position(world, 0f, 0f));
        assertThatThrownBy(derived::build)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not alive");
        assertThatThrownBy(kept::build)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not alive");

        assertThat(world.tables().count()).isEqualTo(tables);
        var alive = world.create();
        assertThat(target(world, world.spawn(kept.with(link(new Bond(), alive)).build()), Bond.class))
                .isEqualTo(alive);
    }

    @Test
    void aPlainReferenceMayHoldADeadHandleOrZero() {
        var dead = world.create();
        world.destroy(dead);

        var withDead = world.template().with(ref(dead)).build();
        var withZero = world.template().with(ref(0L)).build();

        assertThat(world.has(world.spawn(withDead), Ref.class)).isTrue();
        assertThat(world.has(world.spawn(withZero), Ref.class)).isTrue();
    }

    @Test
    void aTemplateOfAnotherWorldIsRefused() {
        var other = world();
        var template = other.template().with(health(1, 0, "")).build();
        var buffer = buffer();

        assertThatThrownBy(() -> world.spawn(template))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("another world");
        assertThatThrownBy(() -> buffer.spawn(template))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("another world");
        assertThat(buffer.size()).isZero();
    }

    // --- State checks ---

    @Test
    void templateAndDeriveThrowDuringATickAndFromAnObserver() {
        var template = goblin();

        world.ticking(true);
        assertThatThrownBy(world::template).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(template::derive).isInstanceOf(IllegalStateException.class);
        world.ticking(false);
        world.observerDepth(1);
        assertThatThrownBy(world::template).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(template::derive).isInstanceOf(IllegalStateException.class);
        world.observerDepth(0);
    }

    @Test
    void buildingAKeptBuilderThrowsDuringATickFromAnObserverAndWhileACursorIsOpenChangingNothing() {
        var builder = world.template().with(world.newValue(Velocity.class)).tag(Enemy.class);
        var tables = world.tables().count();

        world.ticking(true);
        assertThatThrownBy(builder::build).isInstanceOf(IllegalStateException.class);
        world.ticking(false);
        world.observerDepth(1);
        assertThatThrownBy(builder::build).isInstanceOf(IllegalStateException.class);
        world.observerDepth(0);
        world.cursorOpened();
        assertThatThrownBy(builder::build)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cursor");
        world.cursorReturned();

        assertThat(world.tables().count()).isEqualTo(tables);
        builder.build();
        assertThat(world.tables().count()).isEqualTo(tables + 1);
    }

    @Test
    void worldSpawnThrowsDuringATickFromAnObserverAndWhileACursorIsOpen() {
        var template = goblin();
        var count = world.entityCount();

        world.ticking(true);
        assertThatThrownBy(() -> world.spawn(template)).isInstanceOf(IllegalStateException.class);
        world.ticking(false);
        world.observerDepth(1);
        assertThatThrownBy(() -> world.spawn(template)).isInstanceOf(IllegalStateException.class);
        world.observerDepth(0);
        world.cursorOpened();
        assertThatThrownBy(() -> world.spawn(template)).isInstanceOf(IllegalStateException.class);
        world.cursorReturned();

        assertThat(world.entityCount()).isEqualTo(count);
    }

    @Test
    @SuppressWarnings("NullAway")
    void recordingASpawnChecksTheRecordingFlagFirst() {
        var buffer = CommandBuffer.newBuffer(world);

        assertThatThrownBy(() -> buffer.spawn(null)).isInstanceOf(IllegalStateException.class);
        buffer.recording(true);
        assertThatThrownBy(() -> buffer.spawn(null)).isInstanceOf(NullPointerException.class);
    }

    // --- Spawning between ticks ---

    @Test
    void worldSpawnGivesTheTemplatesComponentsAndValues() {
        var entity = world.spawn(goblin());

        assertThat(x(world, entity)).isEqualTo(1f);
        assertThat(y(world, entity)).isEqualTo(2f);
        assertThat(points(world, entity)).isEqualTo(30);
        assertThat(world.has(entity, Enemy.class)).isTrue();
        assertThat(world.has(entity, Velocity.class)).isFalse();
    }

    @Test
    void worldSpawnFiresCreateThenAddsWithTheTemplatesValuesBeforeItReturns() {
        observed(world, log);
        var template = goblin();

        var entity = world.spawn(template);
        assertThat(log).containsExactly("created:" + entity, "health:" + entity + ":30", "position:" + entity);
        log.clear();
        world.add(entity, health(40, 0, ""));

        assertThat(log).isEmpty();
        assertThat(points(world, entity)).isEqualTo(40);
    }

    @Test
    void worldSpawnWithADeadTargetThrowsBeforeAnyChange() {
        observed(world, log);
        var target = world.create();
        var template = world.template().with(link(new Bond(), target)).build();
        world.destroy(target);
        var count = world.entityCount();
        log.clear();

        assertThatThrownBy(() -> world.spawn(template))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not alive");
        assertThat(world.entityCount()).isEqualTo(count);
        assertThat(log).isEmpty();
    }

    @Test
    void aTemplateRelationshipLinksEachSpawnAndFollowsItsPolicy() {
        var ship = world.create();
        var template = world.template()
                .with(link(new Bond(), ship))
                .with(health(1, 0, ""))
                .build();

        var a = world.spawn(template);
        var buffer = buffer();
        buffer.spawn(template);
        flush(buffer);
        var b = buffer.resolvedHandle(0);

        assertThat(sources(world, Bond.class, ship)).containsExactly(b, a);
        world.destroy(ship);
        assertThat(world.isAlive(a)).isFalse();
        assertThat(world.isAlive(b)).isFalse();
    }

    // --- Spawning at a flush ---

    @Test
    void spawnsResolveInBufferOrderMixedWithCreations() {
        var template = goblin();
        var buffer = buffer();

        var first = buffer.spawn(template);
        var created = buffer.create();
        var second = buffer.spawn(template);
        flush(buffer);

        assertThat(first).isNotEqualTo(second).isNegative();
        assertThat(created).isNegative();
        var a = buffer.resolvedHandle(0);
        var b = buffer.resolvedHandle(1);
        var c = buffer.resolvedHandle(2);
        assertThat(List.of(a, b, c)).allMatch(world::isAlive);
        assertThat(world.has(a, Health.class)).isTrue();
        assertThat(world.tableOf(b)).isSameAs(world.tables().root());
        assertThat(world.has(c, Enemy.class)).isTrue();
        assertThat(a).isLessThan(c);
    }

    @Test
    void aSpawnAndTheAddsAndRemovesAfterItOnItsHandleApplyTogetherWithoutARowMove() {
        var template = goblin();
        var tables = world.tables().count();
        var buffer = buffer();

        var entity = buffer.spawn(template);
        recordAdd(buffer, entity, position(world, 7f, 8f));
        flush(buffer);

        var spawned = buffer.resolvedHandle(0);
        assertThat(world.tableOf(spawned)).isSameAs(state(template).target());
        assertThat(world.tables().count()).isEqualTo(tables);
        assertThat(x(world, spawned)).isEqualTo(7f);
        assertThat(points(world, spawned)).isEqualTo(30);
    }

    @Test
    void runBoundariesFollowTheHandleAnotherSpawnAndAnActivation() {
        var template = goblin();
        var buffer = buffer();
        var toggle = toggle(world);

        var a = buffer.spawn(template);
        recordAdd(buffer, a, world.newValue(Velocity.class));
        buffer.recordRemove(a, id(Enemy.class));
        var b = buffer.spawn(template);
        buffer.recordActivation(toggle, false);
        recordAdd(buffer, b, health(99, 0, ""));
        flush(buffer);

        var first = buffer.resolvedHandle(0);
        var second = buffer.resolvedHandle(1);
        assertThat(world.has(first, Velocity.class)).isTrue();
        assertThat(world.has(first, Enemy.class)).isFalse();
        assertThat(points(world, first)).isEqualTo(30);
        assertThat(points(world, second)).isEqualTo(99);
        assertThat(world.has(second, Velocity.class)).isFalse();
        assertThat(toggle.isActive()).isFalse();
    }

    @Test
    void bareSpawnsRecipeSpawnsAndCreationRunsInterleave() {
        var template = goblin();
        var buffer = buffer();

        var bare = buffer.spawn(template);
        var recipe = buffer.spawn(template);
        recordAdd(buffer, recipe, position(world, 9f, 9f));
        var created = buffer.create();
        recordAdd(buffer, created, health(5, 0, ""));
        var again = buffer.spawn(template);
        var other = buffer.spawn(template);
        recordAdd(buffer, other, position(world, 3f, 3f));
        flush(buffer);

        assertThat(List.of(bare, recipe, created, again, other)).doesNotHaveDuplicates();
        assertThat(x(world, buffer.resolvedHandle(0))).isEqualTo(1f);
        assertThat(x(world, buffer.resolvedHandle(1))).isEqualTo(9f);
        assertThat(points(world, buffer.resolvedHandle(2))).isEqualTo(5);
        assertThat(world.has(buffer.resolvedHandle(2), Position.class)).isFalse();
        assertThat(x(world, buffer.resolvedHandle(3))).isEqualTo(1f);
        assertThat(x(world, buffer.resolvedHandle(4))).isEqualTo(3f);
        assertThat(points(world, buffer.resolvedHandle(4))).isEqualTo(30);
    }

    @Test
    void aSpawnRunSeesTheOverwrittenValuesInItsAddObservers() {
        observed(world, log);
        var template = goblin();
        var buffer = buffer();

        var entity = buffer.spawn(template);
        recordAdd(buffer, entity, health(77, 0, ""));
        flush(buffer);

        var spawned = buffer.resolvedHandle(0);
        assertThat(log).containsExactly("created:" + spawned, "health:" + spawned + ":77", "position:" + spawned);
    }

    @Test
    void theSideArrayIsClearedWhenTheBufferCloses() {
        var template = goblin();
        var buffer = buffer();
        buffer.spawn(template);
        buffer.spawn(template);

        assertThat(buffer.spawnState(1)).isNotNull();
        flush(buffer);

        assertThat(buffer.spawnState(0)).isNull();
        assertThat(buffer.spawnState(1)).isNull();
        buffer.recording(true);
        buffer.spawn(template);
        buffer.drain();
        assertThat(buffer.spawnState(0)).isNull();
    }

    // --- Dead targets at a flush ---

    @Test
    void aRemoveRelationshipWithADeadTargetIsLeftOutAndTheRunStillApplies() {
        observed(world, log);
        var target = world.create();
        var template = world.template()
                .with(link(new Leash(), target))
                .with(health(1, 0, ""))
                .build();
        world.destroy(target);
        log.clear();
        var buffer = buffer();

        var entity = buffer.spawn(template);
        recordAdd(buffer, entity, health(2, 0, ""));
        flush(buffer);

        var spawned = buffer.resolvedHandle(0);
        assertThat(world.has(spawned, Leash.class)).isFalse();
        assertThat(points(world, spawned)).isEqualTo(2);
        assertThat(log).containsExactly("created:" + spawned, "health:" + spawned + ":2");
    }

    @Test
    void aDestroySourceRelationshipWithADeadTargetDestroysTheSpawnAndSkipsTheRun() {
        var target = world.create();
        var template = world.template()
                .with(link(new Bond(), target))
                .with(health(1, 0, ""))
                .build();
        world.destroy(target);
        var buffer = buffer();

        var entity = buffer.spawn(template);
        recordAdd(buffer, entity, position(world, 1f, 1f));
        var after = buffer.create();
        flush(buffer);

        assertThat(world.isAlive(buffer.resolvedHandle(0))).isFalse();
        assertThat(world.isAlive(buffer.resolvedHandle(1))).isTrue();
        assertThat(after).isNegative();
    }

    @Test
    void aNoneRelationshipWithADeadTargetIsStoredUnlinked() {
        var target = world.create();
        var template = world.template().with(link(new Grudge(), target)).build();
        world.destroy(target);
        var buffer = buffer();

        buffer.spawn(template);
        flush(buffer);

        var spawned = buffer.resolvedHandle(0);
        assertThat(world.has(spawned, Grudge.class)).isTrue();
        assertThat(target(world, spawned, Grudge.class)).isEqualTo(target);
        var relations = world.relations();
        assertThat(relations == null ? 0 : relations.next(id(Grudge.class), EntityRecords.index(spawned)))
                .isZero();
    }

    // --- Coalesced runs against one-at-a-time application ---

    // Spawns the template under targets[0] and records the run on it; targets[1] is alive, targets[2] is dead. With
    // removals, observers also log Health's removals with the captured points, and Leash's.
    private static Outcome outcome(boolean removals, Run run) {
        var world = world();
        var log = new ArrayList<String>();
        observed(world, log, removals);
        world.track(id(world, Health.class));
        world.track(id(world, Position.class));
        world.track(id(world, Leash.class));
        world.track(id(world, Bond.class));
        var dead = world.create();
        world.destroy(dead);
        var targets = new long[] {world.create(), world.create(), dead};
        var template = world.template()
                .with(link(new Leash(), targets[0]))
                .with(health(30, 0, ""))
                .tag(Enemy.class)
                .build();
        var buffer = buffer(world);
        var entity = buffer.spawn(template);
        run.record(world, buffer, entity, targets);
        flush(world, buffer);
        var spawned = buffer.resolvedHandle(0);
        var state = new ArrayList<String>();
        if (world.isAlive(spawned)) {
            entityState(world, spawned, state);
        } else {
            state.add("destroyed");
        }
        state.add("sources0:" + sources(world, Leash.class, targets[0]));
        state.add("sources1:" + sources(world, Leash.class, targets[1]));
        state.add("bonds:" + sources(world, Bond.class, targets[1]));
        return new Outcome(log, state);
    }

    private static void entityState(WorldImpl world, long spawned, List<String> state) {
        state.add("table:" + componentsOf(world, world.tableOf(spawned)));
        if (world.has(spawned, Health.class)) {
            state.add("points:" + points(world, spawned));
        }
        if (world.has(spawned, Position.class)) {
            state.add("x:" + x(world, spawned));
        }
        for (var component : List.of(Health.class, Position.class, Leash.class, Bond.class)) {
            if (world.has(spawned, component)) {
                state.add(component.getSimpleName() + ":" + addedStamp(world, spawned, component) + "/"
                        + changedStamp(world, spawned, component));
            }
        }
    }

    private static String componentsOf(WorldImpl world, Table table) {
        var components = new ArrayList<Integer>();
        for (var c = 0; c < world.componentCount(); c++) {
            if (table.contains(c)) {
                components.add(c);
            }
        }
        return components.toString();
    }

    // Records each operation, with an activation before it when not coalesced, so it is a run of its own.
    private static Run separated(boolean coalesced, Run... operations) {
        return (world, buffer, entity, targets) -> {
            for (var operation : operations) {
                if (!coalesced) {
                    buffer.recordActivation(toggle(world), true);
                }
                operation.record(world, buffer, entity, targets);
            }
        };
    }

    private static void assertEquivalent(Run... operations) {
        assertEquivalent(false, operations);
    }

    private static void assertEquivalent(boolean removals, Run... operations) {
        var together = outcome(removals, separated(true, operations));
        var oneByOne = outcome(removals, separated(false, operations));

        assertThat(together.state()).isEqualTo(oneByOne.state());
        assertThat(together.log()).isEqualTo(oneByOne.log());
        assertThat(together.state()).isNotEmpty();
    }

    @Test
    void aPerSpawnRelationshipAddAppliesAsOneByOne() {
        assertEquivalent(
                (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, link(new Bond(), targets[1])),
                (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, position(world, 5f, 6f)),
                (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, health(40, 0, "")));
    }

    @Test
    void aRunRemovingATemplateComponentAppliesAsOneByOne() {
        assertEquivalent(
                (world, buffer, entity, targets) -> buffer.recordRemove(entity, id(world, Enemy.class)),
                (world, buffer, entity, targets) -> buffer.recordRemove(entity, id(world, Health.class)),
                (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, position(world, 1f, 1f)));
    }

    @Test
    void aRunOverwritingTheTemplatesRelationshipAppliesAsOneByOne() {
        assertEquivalent(
                (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, link(new Leash(), targets[1])),
                (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, health(12, 0, "")));
    }

    @Test
    void aRunRemovingTheTemplatesOwnRelationshipAppliesAsOneByOne() {
        assertEquivalent(
                (world, buffer, entity, targets) -> buffer.recordRemove(entity, id(world, Leash.class)),
                (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, position(world, 2f, 3f)));
    }

    @Test
    void aRunHoldingAnObservedRemovalAppliesOneByOneAndItsObserverCapturesTheOverwrittenValue() {
        var outcome = outcome(
                true,
                separated(
                        true,
                        (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, health(40, 0, "")),
                        (world, buffer, entity, targets) -> buffer.recordRemove(entity, id(world, Health.class)),
                        (world, buffer, entity, targets) -> buffer.recordRemove(entity, id(world, Leash.class)),
                        (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, position(world, 4f, 4f))));

        assertThat(outcome.log()).anyMatch(entry -> entry.startsWith("healthLost:") && entry.endsWith(":40"));
        assertThat(outcome.log()).anyMatch(entry -> entry.startsWith("leashLost:"));
        assertEquivalent(
                true,
                (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, health(40, 0, "")),
                (world, buffer, entity, targets) -> buffer.recordRemove(entity, id(world, Health.class)),
                (world, buffer, entity, targets) -> buffer.recordRemove(entity, id(world, Leash.class)),
                (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, position(world, 4f, 4f)));
    }

    @Test
    void aPerSpawnDestroySourceAddWithADeadTargetUnderALiveTemplateAppliesAsOneByOne() {
        var outcome = outcome(
                true,
                separated(
                        true,
                        (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, position(world, 1f, 1f)),
                        (world, buffer, entity, targets) ->
                                recordAdd(world, buffer, entity, link(new Bond(), targets[2])),
                        (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, health(9, 0, ""))));

        assertThat(outcome.state()).contains("destroyed");
        assertEquivalent(
                true,
                (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, position(world, 1f, 1f)),
                (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, link(new Bond(), targets[2])),
                (world, buffer, entity, targets) -> recordAdd(world, buffer, entity, health(9, 0, "")));
    }

    // --- Templates and the members of an engine built after them ---

    private EngineImpl engine(GeneratedSystem system, GeneratedObserver observer) {
        var contribution = new ObserversTest.Hosted(
                List.of(system.info(), observer.info()), context -> new GeneratedSystem[] {system}, context ->
                        new GeneratedObserver[] {observer});
        return new EngineImpl(
                world, new LinkedHashSet<>(List.of(contribution)), SHIPPED, Set.of(), EngineConfig.defaults());
    }

    @Test
    void templateTablesMatchNoSystemOrObserverOfALaterEngineAndGetNoStampColumnsFromIt() {
        var template = goblin();
        var health = Health.class.getName();
        var system = new ScriptedSystem(
                new SystemInfo(HOST, "scan", 0, Update.class.getName(), health)
                        .withChanges(new String[] {health}, new String[0]),
                new ArrayList<>());
        engine(system, logger(world, log, "health", 1, Health.class));

        var row = state(template).row();
        var target = state(template).target();
        var matched = new ArrayList<Table>();
        for (var t = 0; t < system.tableCount(); t++) {
            matched.add(system.table(t));
        }
        assertThat(matched).contains(target).doesNotContain(row);
        assertThat(row.tracksAny()).isFalse();
        assertThat(target.tracks(id(Health.class))).isTrue();
        var entity = world.spawn(template);
        assertThat(log).contains("health:" + entity + ":30");
        assertThat(changedStamp(world, entity, Health.class)).isEqualTo(world.counter());
    }

    @Test
    void aSystemAndAnObserverCannotUseTemplatesAndTheirRefusalsCreateAndMatchNoTable() {
        var base = goblin();
        var kept = world.template().with(health(5, 0, "")).with(world.newValue(Velocity.class));
        var armed = new boolean[1];
        var refusals = new int[1];
        Runnable attempts = () -> {
            if (!armed[0]) {
                return;
            }
            assertThatThrownBy(world::template).isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(base::derive).isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(kept::build).isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> world.spawn(base)).isInstanceOf(IllegalStateException.class);
            refusals[0]++;
        };
        var system = new ScriptedSystem(
                new SystemInfo(HOST, "scan", 0, Update.class.getName(), Health.class.getName()), new ArrayList<>());
        system.step(attempts::run);
        var engine = engine(
                system,
                new Probe(new ObserverInfo(HOST, "probe", 1, ObserverEvent.ADD, Position.class.getName()), attempts));
        var entity = world.create();
        world.add(entity, health(1, 0, ""));
        world.add(entity, position(world, 0f, 0f));
        world.remove(entity, Position.class);
        var tables = world.tables().count();
        var matched = system.tableCount();
        var entities = world.entityCount();

        armed[0] = true;
        engine.systems(Update.class).tick(1f);
        world.add(entity, position(world, 0f, 0f));

        assertThat(refusals[0]).isEqualTo(2);
        assertThat(world.tables().count()).isEqualTo(tables);
        assertThat(system.tableCount()).isEqualTo(matched);
        assertThat(world.entityCount()).isEqualTo(entities);
    }

    // --- Table.copyRow ---

    @Test
    void copyRowCopiesEveryCellOfATableOfTheSameComponents() {
        var template = goblin();
        var source = state(template).row();
        var target = new Table(0, world.descriptors(), new int[] {id(Health.class), id(Position.class)}, 1);
        target.append(42L);

        target.copyRow(0, source, 0);

        var health = target.column(id(Health.class));
        assertThat(target.ints(health + 1)[0]).isEqualTo(30);
        assertThat(target.references(health + 2)[0]).isEqualTo("goblin");
        assertThat(target.floats(target.column(id(Position.class)))[0]).isEqualTo(1f);
        assertThat(target.entities()[0]).isEqualTo(42L);
        assertThatThrownBy(() -> target.copyRow(1, source, 0)).isInstanceOf(IndexOutOfBoundsException.class);
    }

    /// Operations recorded on a spawned entity's provisional handle.
    private interface Run {
        void record(WorldImpl world, CommandBuffer buffer, long entity, long[] targets);
    }

    /// The events logged and the entity's state after a run.
    private record Outcome(List<String> log, List<String> state) {}

    /// An observer running an action on each batch.
    static final class Probe extends GeneratedObserver {
        private final Runnable action;

        Probe(ObserverInfo info, Runnable action) {
            super(info, new Object());
            this.action = action;
        }

        @Override
        public void dispatch(EventBatch batch) {
            action.run();
        }
    }

    /// An observer logging its method and each entity, with its Health points when it observes Health and the
    /// batch's table holds them.
    static final class Logger extends GeneratedObserver {
        private final List<String> log;
        private final int health;

        Logger(ObserverInfo info, List<String> log, WorldImpl world) {
            super(info, new Object());
            this.log = log;
            health = id(world, Health.class);
        }

        @Override
        public void dispatch(EventBatch batch) {
            var matches = matches();
            for (var i = 0; i < batch.size(); i++) {
                if (!matches[batch.tableId(i)]) {
                    continue;
                }
                var table = batch.table(i);
                var column = table.column(health);
                var value = info().method().startsWith("health") && column >= 0
                        ? ":" + table.ints(column + 1)[batch.row(i)]
                        : "";
                log.add(info().method() + ":" + batch.entity(i) + value);
            }
        }
    }
}
