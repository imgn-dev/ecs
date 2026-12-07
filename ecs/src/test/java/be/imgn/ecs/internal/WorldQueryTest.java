package be.imgn.ecs.internal;

import static be.imgn.ecs.internal.Fixtures.health;
import static be.imgn.ecs.internal.Fixtures.position;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Cursor;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Query;
import be.imgn.ecs.Store;
import be.imgn.ecs.components.Enemy;
import be.imgn.ecs.components.EnemyDescriptor;
import be.imgn.ecs.components.EnemyImpl;
import be.imgn.ecs.components.Frozen;
import be.imgn.ecs.components.FrozenDescriptor;
import be.imgn.ecs.components.Health;
import be.imgn.ecs.components.HealthDescriptor;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionDescriptor;
import be.imgn.ecs.components.Velocity;
import be.imgn.ecs.components.VelocityDescriptor;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/// Queries built with `World.query` and their cursors between ticks: matching, counts, the pool, the frozen
/// structure, `World.commands()` and store reads through cursors.
class WorldQueryTest {

    private final WorldImpl world = Fixtures.world();

    private long entity(Object... components) {
        var entity = world.create();
        for (var component : components) {
            world.add(entity, component);
        }
        return entity;
    }

    private static List<Long> scan(Query query) {
        var entities = new ArrayList<Long>();
        try (var cursor = query.cursor()) {
            while (cursor.next()) {
                entities.add(cursor.entity());
            }
        }
        return entities;
    }

    @Test
    void matchesTablesCreatedBeforeAndAfterTheQuery() {
        var before = entity(position(world, 1, 0), new EnemyImpl());
        var other = entity(position(world, 2, 0), new Frozen());
        var query = world.query(Aspect.with(Position.class).without(Frozen.class));

        var after = entity(position(world, 3, 0), new Health());
        var excluded = entity(position(world, 4, 0), new Health(), new Frozen());

        assertThat(scan(query)).containsExactlyInAnyOrder(before, after);
        assertThat(query.contains(other)).isFalse();
        assertThat(query.contains(excluded)).isFalse();
        assertThat(query.count()).isEqualTo(2);
    }

    @Test
    void matchesAlternatives() {
        var enemy = entity(position(world, 1, 0), new EnemyImpl());
        var frozen = entity(new Frozen());
        var both = entity(new EnemyImpl(), new Frozen(), new Health());
        entity(position(world, 2, 0));
        var query = world.query(Aspect.with().withAny(Enemy.class, Frozen.class).without(Health.class));
        var any = world.query(Aspect.with(Position.class).withAny(Enemy.class));

        assertThat(scan(query)).containsExactlyInAnyOrder(enemy, frozen);
        assertThat(query.contains(both)).isFalse();
        assertThat(scan(any)).containsExactly(enemy);
    }

    // Each set alone rejects tables created after the query: one lacking a required component, one holding an
    // excluded one, one holding no alternative.
    @Test
    void eachSetRejectsTablesCreatedAfterTheQuery() {
        var required = world.query(Aspect.with(Position.class));
        var excluding = world.query(Aspect.with(Health.class).without(Frozen.class));
        var alternative = world.query(Aspect.with().withAny(Enemy.class));

        var withoutPosition = entity(new Health());
        var excluded = entity(new Health(), new Frozen());
        var noAlternative = entity(position(world, 1, 0), new Frozen());

        assertThat(required.contains(withoutPosition)).isFalse();
        assertThat(required.contains(noAlternative)).isTrue();
        assertThat(excluding.contains(excluded)).isFalse();
        assertThat(excluding.contains(withoutPosition)).isTrue();
        assertThat(alternative.contains(noAlternative)).isFalse();
        assertThat(alternative.count()).isZero();
    }

    @Test
    void buildsANewQueryPerCall() {
        var aspect = Aspect.with(Position.class);

        assertThat(world.query(aspect)).isNotSameAs(world.query(aspect));
    }

    @Test
    void rejectsInvalidAspects() {
        assertThatThrownBy(() -> world.query(Aspect.with(String.class)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Not a component type: java.lang.String");
        assertThatThrownBy(() -> world.query(Aspect.with().without(Frozen.class)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("needs a requirement");
        assertThatThrownBy(() -> world.query(Aspect.with()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("needs a requirement");
        assertThatThrownBy(() -> world.query(Aspect.with(Frozen.class).without(Frozen.class)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("The aspect can never match: " + Frozen.class.getName() + " is both required and excluded");
        assertThatThrownBy(() -> world.query(
                        Aspect.with().withAny(Frozen.class, Enemy.class).without(Enemy.class, Frozen.class)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("The aspect can never match: every alternative is excluded");
    }

    @Test
    @SuppressWarnings("NullAway")
    void rejectsNull() {
        entity(position(world, 1, 2));
        var query = world.query(Aspect.with(Position.class));
        var positions = world.store(Position.class);

        assertThatThrownBy(() -> world.query(null)).isInstanceOf(NullPointerException.class);
        try (var cursor = query.cursor()) {
            assertThat(cursor.next()).isTrue();
            assertThatThrownBy(() -> positions.read(cursor, null)).isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> positions.read(null, world.newValue(Position.class)))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Test
    void countsAndTestsMembership() {
        var query = world.query(Aspect.with(Health.class));
        assertThat(query.count()).isZero();

        var first = entity(new Health());
        var second = entity(new Health(), new EnemyImpl());
        var outside = entity(new EnemyImpl());

        assertThat(query.count()).isEqualTo(2);
        assertThat(query.contains(first)).isTrue();
        assertThat(query.contains(second)).isTrue();
        assertThat(query.contains(outside)).isFalse();

        world.destroy(first);
        assertThat(query.contains(first)).isFalse();
        assertThat(query.count()).isEqualTo(1);
        // A stale handle whose index a matching entity took again.
        var recycled = entity(new Health());
        assertThat(EntityRecords.index(recycled)).isEqualTo(EntityRecords.index(first));
        assertThat(query.contains(first)).isFalse();
        assertThat(query.contains(recycled)).isTrue();
        world.destroy(recycled);
        world.add(outside, new Health());
        assertThat(query.contains(outside)).isTrue();
        assertThatThrownBy(() -> query.contains(Long.MIN_VALUE | 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("provisional");
    }

    @Test
    void containsCoversTablesCreatedAfterTheQuery() {
        var query = world.query(Aspect.with(Frozen.class));
        var entities = new ArrayList<Long>();
        // Many tables, so the per-table flags grow past their initial size.
        for (var i = 0; i < 20; i++) {
            var entity = entity(new Frozen());
            entities.add(entity);
            if ((i & 1) == 0) {
                world.add(entity, position(world, i, 0));
            }
            if ((i & 2) == 0) {
                world.add(entity, new Health());
            }
            if ((i & 4) == 0) {
                world.add(entity, new EnemyImpl());
            }
            if ((i & 8) == 0) {
                world.add(entity, world.newValue(Velocity.class));
            }
        }
        var unfrozen = entity(new EnemyImpl(), new Health(), position(world, 0, 0), world.newValue(Velocity.class));

        assertThat(entities).allMatch(entity -> query.contains(entity));
        assertThat(query.contains(unfrozen)).isFalse();
        assertThat(scan(query)).containsExactlyInAnyOrderElementsOf(entities);
    }

    @Test
    void poolHasTheConfiguredDepth() {
        var deep = new WorldImpl(
                new LinkedHashSet<>(List.of(new PositionDescriptor(), new FrozenDescriptor())),
                EngineConfig.defaults().cursorPoolDepth(2));
        var query = deep.query(Aspect.with(Frozen.class));

        var first = query.cursor();
        var second = query.cursor();
        assertThatThrownBy(query::cursor)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("2 pooled cursors are all in use");
        second.close();
        assertThat(query.cursor()).isSameAs(second);
        first.close();
        second.close();
    }

    @Test
    void exhaustionFreesTheSlotOfAPoolOfOne() {
        var single = new WorldImpl(
                new LinkedHashSet<>(List.of(new PositionDescriptor(), new FrozenDescriptor())),
                EngineConfig.defaults().cursorPoolDepth(1));
        var entity = single.create();
        single.add(entity, new Frozen());
        var query = single.query(Aspect.with(Frozen.class));

        var cursor = query.cursor();
        assertThatThrownBy(query::cursor).isInstanceOf(IllegalStateException.class);
        assertThat(cursor.next()).isTrue();
        assertThat(cursor.next()).isFalse();
        var again = query.cursor();
        assertThat(again).isSameAs(cursor);
        assertThat(again.next()).isTrue();
        assertThat(again.entity()).isEqualTo(entity);
        again.close();
    }

    @Test
    void defaultPoolHoldsFourCursors() {
        var query = world.query(Aspect.with(Frozen.class));
        var cursors = new ArrayList<Cursor>();
        for (var i = 0; i < 4; i++) {
            cursors.add(query.cursor());
        }

        assertThat(cursors).doesNotHaveDuplicates();
        assertThatThrownBy(query::cursor).isInstanceOf(IllegalStateException.class);
        cursors.forEach(Cursor::close);
    }

    @Test
    void poolDepthMustBeFromOneToThirtyTwo() {
        assertThat(EngineConfig.defaults().cursorPoolDepth()).isEqualTo(4);
        assertThat(EngineConfig.defaults().cursorPoolDepth(1).cursorPoolDepth()).isEqualTo(1);
        assertThat(EngineConfig.defaults().cursorPoolDepth(32).cursorPoolDepth())
                .isEqualTo(32);
        assertThatThrownBy(() -> EngineConfig.defaults().cursorPoolDepth(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("cursorPoolDepth must be from 1 to 32: 0");
        assertThatThrownBy(() -> EngineConfig.defaults().cursorPoolDepth(33))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("cursorPoolDepth must be from 1 to 32: 33");
    }

    @Test
    void aPoolOfThirtyTwoCursorsUsesEverySlot() {
        var deep = new WorldImpl(
                new LinkedHashSet<>(List.of(new FrozenDescriptor())),
                EngineConfig.defaults().cursorPoolDepth(32));
        var query = deep.query(Aspect.with(Frozen.class));
        var cursors = new ArrayList<Cursor>();
        for (var i = 0; i < 32; i++) {
            cursors.add(query.cursor());
        }

        assertThat(cursors).doesNotHaveDuplicates();
        assertThatThrownBy(query::cursor).isInstanceOf(IllegalStateException.class);
        cursors.forEach(Cursor::close);
        assertThat(deep.openCursors()).isZero();
    }

    @Test
    void aCursorReturnsWhenExhausted() {
        var entity = entity(new Frozen());
        var query = world.query(Aspect.with(Frozen.class));

        var cursor = query.cursor();
        assertThat(world.openCursors()).isEqualTo(1);
        assertThat(cursor.next()).isTrue();
        assertThat(cursor.entity()).isEqualTo(entity);
        assertThat(cursor.next()).isFalse();
        assertThat(world.openCursors()).isZero();

        cursor.close();
        assertThat(world.openCursors()).isZero();
        assertThat(cursor.next()).isFalse();
        assertThatThrownBy(cursor::entity)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not on an entity");
        assertThat(world.openCursors()).isZero();
    }

    @Test
    void aCursorReturnsWhenClosed() {
        entity(new Frozen());
        entity(new Frozen());
        var query = world.query(Aspect.with(Frozen.class));

        var cursor = query.cursor();
        assertThat(cursor.next()).isTrue();
        cursor.close();
        assertThat(world.openCursors()).isZero();
        cursor.close();
        assertThat(world.openCursors()).isZero();

        assertThat(cursor.next()).isFalse();
        assertThatThrownBy(cursor::entity).isInstanceOf(IllegalStateException.class);
        assertThat(world.openCursors()).isZero();
    }

    @Test
    void aFreshCursorIsNotOnAnEntity() {
        entity(new Frozen());
        var query = world.query(Aspect.with(Frozen.class));

        try (var cursor = query.cursor()) {
            assertThatThrownBy(cursor::entity).isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    void anEmptyQueryReturnsItsCursorAtTheFirstNext() {
        entity(position(world, 0, 0));
        entity(new Frozen());
        world.destroy(entity(new Frozen(), new EnemyImpl()));
        var query = world.query(Aspect.with(Enemy.class));

        var cursor = query.cursor();
        assertThat(cursor.next()).isFalse();
        assertThat(world.openCursors()).isZero();
    }

    @Test
    void skipsEmptyTables() {
        var first = entity(new Frozen());
        world.destroy(entity(new Frozen(), new EnemyImpl()));
        var last = entity(new Frozen(), new Health());
        var query = world.query(Aspect.with(Frozen.class));

        assertThat(scan(query)).containsExactly(first, last);
    }

    @Test
    void cursorsReturnInAnyOrderAndCountOnce() {
        entity(new Frozen());
        var query = world.query(Aspect.with(Frozen.class));

        var a = query.cursor();
        var b = query.cursor();
        var c = query.cursor();
        assertThat(world.openCursors()).isEqualTo(3);
        b.close();
        assertThat(world.openCursors()).isEqualTo(2);
        b.close();
        assertThat(world.openCursors()).isEqualTo(2);
        assertThat(a.next()).isTrue();
        assertThat(a.next()).isFalse();
        assertThat(world.openCursors()).isEqualTo(1);
        a.close();
        assertThat(world.openCursors()).isEqualTo(1);
        c.close();
        assertThat(world.openCursors()).isZero();
    }

    @Test
    void nestedCursorsOverTheSameQuery() {
        var first = entity(new Frozen());
        var second = entity(new Frozen(), new EnemyImpl());
        var query = world.query(Aspect.with(Frozen.class));
        var pairs = new ArrayList<List<Long>>();

        for (var a = query.cursor(); a.next(); ) {
            for (var b = query.cursor(); b.next(); ) {
                pairs.add(List.of(a.entity(), b.entity()));
            }
        }

        assertThat(pairs)
                .containsExactly(
                        List.of(first, first), List.of(first, second), List.of(second, first), List.of(second, second));
        assertThat(world.openCursors()).isZero();
    }

    @Test
    void aDedicatedCursorStartsOverAfterItReturns() {
        var first = entity(new Frozen());
        var second = entity(new Frozen());
        var query = world.query(Aspect.with(Frozen.class));
        var cursor = query.newCursor();
        assertThat(world.openCursors()).isZero();

        assertThat(cursor.next()).isTrue();
        assertThat(world.openCursors()).isEqualTo(1);
        assertThat(cursor.entity()).isEqualTo(first);
        assertThat(cursor.next()).isTrue();
        assertThat(cursor.entity()).isEqualTo(second);
        assertThat(cursor.next()).isFalse();
        assertThat(world.openCursors()).isZero();
        assertThatThrownBy(cursor::entity).isInstanceOf(IllegalStateException.class);

        assertThat(cursor.next()).isTrue();
        assertThat(cursor.entity()).isEqualTo(first);
        cursor.close();
        assertThat(world.openCursors()).isZero();
        cursor.close();
        assertThat(world.openCursors()).isZero();
        assertThat(cursor.next()).isTrue();
        assertThat(cursor.entity()).isEqualTo(first);
        cursor.close();
        assertThat(query.newCursor()).isNotSameAs(cursor);
    }

    @Test
    void anOpenCursorFreezesTheStructure() {
        var entity = entity(new Frozen(), position(world, 1, 2));
        var other = entity(new Health());
        var positions = world.store(Position.class);
        var frozenTags = world.store(Frozen.class);
        var healths = world.store(Health.class);
        var query = world.query(Aspect.with(Frozen.class));
        var cursor = query.cursor();

        assertThat(List.of(
                        catchThrowable(world::create),
                        catchThrowable(() -> world.destroy(other)),
                        catchThrowable(() -> world.add(other, new EnemyImpl())),
                        catchThrowable(() -> world.add(other, Enemy.class)),
                        catchThrowable(() -> world.remove(entity, Frozen.class)),
                        catchThrowable(world::trim),
                        catchThrowable(() -> positions.add(other, position(world, 0, 0))),
                        catchThrowable(() -> positions.add(other)),
                        catchThrowable(() -> positions.remove(entity)),
                        catchThrowable(() -> frozenTags.add(other)),
                        catchThrowable(() -> frozenTags.add(other, new Frozen())),
                        catchThrowable(() -> frozenTags.remove(entity)),
                        catchThrowable(() -> healths.add(entity, new Health())),
                        catchThrowable(() -> healths.add(entity)),
                        catchThrowable(() -> healths.remove(other))))
                .allSatisfy(thrown -> assertThat(thrown)
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessage("Structural changes are frozen while a cursor is open; record them through"
                                + " World.commands()"));
        // The refused calls changed nothing.
        assertThat(world.has(entity, Frozen.class)).isTrue();
        assertThat(world.has(entity, Position.class)).isTrue();
        assertThat(world.has(entity, Health.class)).isFalse();
        assertThat(world.has(other, Health.class)).isTrue();
        assertThat(world.has(other, Enemy.class)).isFalse();
        assertThat(world.has(other, Frozen.class)).isFalse();
        assertThat(world.has(other, Position.class)).isFalse();

        var read = world.newValue(Position.class);
        positions.read(entity, read);
        assertThat(read.x()).isEqualTo(1f);
        positions.write(entity, position(world, 5, 6));
        assertThat(world.has(entity, Frozen.class)).isTrue();
        assertThat(world.isAlive(entity)).isTrue();
        assertThat(world.entityCount()).isEqualTo(2);
        assertThat(positions.has(entity)).isTrue();
        assertThat(world.store(Health.class)).isNotNull();
        assertThat(world.query(Aspect.with(Health.class)).count()).isEqualTo(1);
        var commands = world.commands();
        frozenTags.remove(commands, entity);
        assertThat(world.has(entity, Frozen.class)).isTrue();

        cursor.close();
        assertThat(world.has(entity, Frozen.class)).isFalse();
        positions.read(entity, read);
        assertThat(read.x()).isEqualTo(5f);
        var created = world.create();
        world.add(created, new Health());
        world.destroy(other);
        world.trim();
    }

    @Test
    void worldCommandsApplyWhenTheLastCursorReturns() {
        var first = entity(new Frozen());
        var second = entity(new Frozen());
        var query = world.query(Aspect.with(Frozen.class));
        var healths = world.store(Health.class);
        var commands = world.commands();
        assertThat(world.commands()).isSameAs(commands);

        var outer = query.cursor();
        var inner = query.cursor();
        assertThat(inner.next()).isTrue();
        var created = commands.create();
        healths.add(commands, created, health(7, 0, ""));
        commands.destroy(first);
        inner.close();
        assertThat(world.isAlive(first)).isTrue();
        assertThat(world.entityCount()).isEqualTo(2);

        outer.close();
        assertThat(world.isAlive(first)).isFalse();
        assertThat(world.isAlive(second)).isTrue();
        assertThat(world.entityCount()).isEqualTo(2);
        assertThat(world.query(Aspect.with(Health.class)).count()).isEqualTo(1);
    }

    @Test
    void worldCommandsRecordOnlyWhileACursorIsOpen() {
        var entity = entity(new Frozen());
        var query = world.query(Aspect.with(Frozen.class));
        var frozenTags = world.store(Frozen.class);
        var commands = world.commands();

        assertThat(List.of(
                        catchThrowable(commands::create),
                        catchThrowable(() -> commands.destroy(entity)),
                        catchThrowable(() -> frozenTags.remove(commands, entity))))
                .allSatisfy(thrown -> assertThat(thrown)
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessage("World.commands() records only while a cursor opened between ticks is open"));

        for (var cursor = query.cursor(); cursor.next(); ) {
            frozenTags.remove(commands, cursor.entity());
        }
        assertThat(world.has(entity, Frozen.class)).isFalse();
        assertThatThrownBy(commands::create).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void worldCommandsObtainedWhileACursorIsOpenRecord() {
        var entity = entity(new Frozen());
        var query = world.query(Aspect.with(Frozen.class));

        try (var cursor = query.cursor()) {
            assertThat(cursor.next()).isTrue();
            world.commands().destroy(cursor.entity());
        }

        assertThat(world.isAlive(entity)).isFalse();
    }

    @Test
    void aFailingApplyDiscardsWorldCommandsAndReturnsTheCursor() {
        var entity = entity(new Frozen());
        var query = world.query(Aspect.with(Frozen.class));
        var foreign = CommandBuffer.newBuffer(world);
        foreign.recording(true);
        var provisional = foreign.create();
        var commands = world.commands();
        var cursor = query.cursor();
        commands.destroy(entity);
        commands.destroy(provisional);

        assertThatThrownBy(cursor::close)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("is used before the buffer that created it is applied");
        assertThat(world.openCursors()).isZero();
        assertThat(cursor.next()).isFalse();
        assertThat(world.isAlive(entity)).isFalse();
        assertThatThrownBy(commands::create).isInstanceOf(IllegalStateException.class);

        var again = query.cursor();
        again.close();
        assertThat(world.openCursors()).isZero();
    }

    @Test
    void storesReadThroughCursors() {
        var first = entity(position(world, 1, 2), new Frozen());
        var second = entity(position(world, 3, 4), new Frozen(), new EnemyImpl());
        var lacking = entity(new Frozen(), new Health());
        var query = world.query(Aspect.with(Frozen.class));
        var positions = world.store(Position.class);
        var frozenTags = world.store(Frozen.class);
        var value = world.newValue(Position.class);
        var read = new ArrayList<Float>();

        var cursor = query.cursor();
        assertThatThrownBy(() -> positions.read(cursor, value))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not on an entity");
        while (cursor.next()) {
            if (cursor.entity() == lacking) {
                assertThatThrownBy(() -> positions.read(cursor, value))
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessage("Entity " + lacking + " lacks component " + Position.class.getName());
            } else {
                positions.read(cursor, value);
                read.add(value.x());
                read.add(value.y());
            }
            frozenTags.read(cursor, new Frozen());
        }
        assertThat(read).containsExactly(1f, 2f, 3f, 4f);
        assertThatThrownBy(() -> positions.read(cursor, value)).isInstanceOf(IllegalStateException.class);
        assertThat(query.contains(first)).isTrue();
        assertThat(query.contains(second)).isTrue();
    }

    @Test
    void aTagStoreReadThroughACursorChecksPresence() {
        var tagged = entity(new Frozen(), new Health());
        var untagged = entity(new Health());
        var query = world.query(Aspect.with(Health.class));
        var frozenTags = world.store(Frozen.class);

        for (var cursor = query.cursor(); cursor.next(); ) {
            if (cursor.entity() == tagged) {
                frozenTags.read(cursor, new Frozen());
            } else {
                assertThat(cursor.entity()).isEqualTo(untagged);
                assertThatThrownBy(() -> frozenTags.read(cursor, new Frozen()))
                        .isInstanceOf(IllegalArgumentException.class);
            }
        }
    }

    @Test
    void fieldComponentsReadThroughCursors() {
        entity(health(5, 2, "knight"), new Frozen());
        var query = world.query(Aspect.with(Health.class));
        var healths = world.store(Health.class);
        var value = new Health();

        for (var cursor = query.cursor(); cursor.next(); ) {
            healths.read(cursor, value);
        }

        assertThat(value.points).isEqualTo(5);
        assertThat(value.describe()).isEqualTo("knight:2");
    }

    @Test
    void storeReadsFollowTheTableAcrossGrowth() {
        var query = world.query(Aspect.with(Position.class, Frozen.class));
        var positions = world.store(Position.class);
        var frozenTags = world.store(Frozen.class);
        var value = world.newValue(Position.class);
        var seeds = new ArrayList<Long>();
        seeds.add(entity(position(world, 0, 0), new Frozen()));
        var table = world.tableOf(seeds.getFirst());
        var capacity = table.capacity();
        for (var i = 1; i < capacity; i++) {
            seeds.add(entity(position(world, i, 0), new Frozen()));
        }
        var extra = new ArrayList<Long>();
        for (var i = 0; i < capacity; i++) {
            extra.add(entity(position(world, capacity + i, 0)));
        }

        var sum = 0f;
        for (var cursor = query.cursor(); cursor.next(); ) {
            positions.read(cursor, value);
            sum += value.x();
        }
        assertThat(sum).isEqualTo(sumBelow(capacity));

        var commands = world.commands();
        try (var cursor = query.cursor()) {
            for (var entity : extra) {
                frozenTags.add(commands, entity);
            }
            assertThat(cursor.next()).isTrue();
        }
        assertThat(table.capacity()).isGreaterThan(capacity);

        assertThat(sumThroughCursor(query, positions, value)).isEqualTo(sumBelow(2 * capacity));

        for (var entity : extra) {
            world.destroy(entity);
        }
        world.trim();
        assertThat(table.capacity()).isEqualTo(capacity);
        for (var i = 0; i < capacity; i++) {
            positions.write(seeds.get(i), position(world, 100 + i, 0));
        }
        assertThat(sumThroughCursor(query, positions, value)).isEqualTo(100f * capacity + sumBelow(capacity));
    }

    private static float sumThroughCursor(Query query, Store<Position> positions, Position value) {
        var sum = 0f;
        for (var cursor = query.cursor(); cursor.next(); ) {
            positions.read(cursor, value);
            sum += value.x();
        }
        return sum;
    }

    private static float sumBelow(int n) {
        return n * (n - 1) / 2f;
    }

    @Test
    void storeReadsAlternateBetweenCursorsInDifferentTables() {
        entity(position(world, 1, 0), new Frozen());
        entity(position(world, 2, 0), new Frozen(), new EnemyImpl());
        var query = world.query(Aspect.with(Position.class));
        var positions = world.store(Position.class);
        var a = world.newValue(Position.class);
        var b = world.newValue(Position.class);
        var pairs = new ArrayList<String>();

        for (var outer = query.cursor(); outer.next(); ) {
            for (var inner = query.cursor(); inner.next(); ) {
                positions.read(outer, a);
                positions.read(inner, b);
                pairs.add(a.x() + "-" + b.x());
            }
        }

        assertThat(pairs).containsExactly("1.0-1.0", "1.0-2.0", "2.0-1.0", "2.0-2.0");
    }

    @Test
    void aWorldOfOnlyItsOwnComponents() {
        var small = new WorldImpl(
                new LinkedHashSet<>(List.of(new HealthDescriptor(), new EnemyDescriptor())), EngineConfig.defaults());
        assertThatThrownBy(() -> small.query(Aspect.with(Position.class))).isInstanceOf(IllegalArgumentException.class);
        assertThat(small.query(Aspect.with(Health.class).without(Enemy.class)).count())
                .isZero();
        assertThat(new WorldImpl(new LinkedHashSet<>(List.of(new VelocityDescriptor())), EngineConfig.defaults())
                        .query(Aspect.with(Velocity.class))
                        .count())
                .isZero();
    }
}
