package be.imgn.ecs.internal;

import static be.imgn.ecs.internal.Fixtures.described;
import static be.imgn.ecs.internal.Fixtures.health;
import static be.imgn.ecs.internal.Fixtures.id;
import static be.imgn.ecs.internal.Fixtures.points;
import static be.imgn.ecs.internal.Fixtures.position;
import static be.imgn.ecs.internal.Fixtures.x;
import static be.imgn.ecs.internal.Fixtures.y;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.components.Enemy;
import be.imgn.ecs.components.EnemyImpl;
import be.imgn.ecs.components.Frozen;
import be.imgn.ecs.components.FrozenImpl;
import be.imgn.ecs.components.Health;
import be.imgn.ecs.components.HealthImpl;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionImpl;
import be.imgn.ecs.components.PositionStore;
import java.util.List;
import org.junit.jupiter.api.Test;

/// The world's stores and the world's calls added with them, between ticks.
class StoreTest {

    private final WorldImpl world = Fixtures.world();
    private final long provisional = Long.MIN_VALUE | 5L << 32 | 3L;

    @Test
    void worldStoreIsOneInstancePerComponent() {
        var positions = world.store(Position.class);

        assertThat(positions).isExactlyInstanceOf(PositionStore.class);
        assertThat(world.store(Position.class)).isSameAs(positions);
        assertThat(world.store(Health.class)).isNotSameAs(positions);
        assertThatThrownBy(() -> world.store(String.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("java.lang.String");
        assertThatThrownBy(() -> world.store(PositionImpl.class)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void storesReadAndWriteValuesOfEveryOrigin() {
        var positions = world.store(Position.class);
        var entity = world.create();
        var own = new WorldImplTest.OwnPosition();
        own.x(1);
        own.y(2);
        positions.add(entity, own);
        assertThat(x(world, entity)).isEqualTo(1f);

        var generated = world.newValue(Position.class);
        positions.read(entity, generated);
        assertThat(generated.y()).isEqualTo(2f);
        generated.x(3);
        positions.write(entity, generated);
        assertThat(x(world, entity)).isEqualTo(3f);

        var into = new WorldImplTest.OwnPosition();
        positions.read(entity, into);
        assertThat(into.x()).isEqualTo(3f);
        assertThat(into.y()).isEqualTo(2f);
        into.y(4);
        positions.write(entity, into);
        assertThat(y(world, entity)).isEqualTo(4f);

        var other = world.create();
        positions.add(other, generated);
        assertThat(x(world, other)).isEqualTo(3f);
    }

    @Test
    void storesCopyEveryMemberOfAFieldComponent() {
        var healths = world.store(Health.class);
        var entity = world.create();
        healths.add(entity, health(7, 3, "knight"));

        var plain = new Health();
        healths.read(entity, plain);
        assertThat(plain.points).isEqualTo(7);
        assertThat(plain.describe()).isEqualTo("knight:3");

        var generated = world.newValue(Health.class);
        healths.read(entity, generated);
        assertThat(generated.points).isEqualTo(7);
        assertThat(generated.describe()).isEqualTo("knight:3");

        var elite = new WorldImplTest.Elite();
        elite.points = 9;
        elite.equip(4, "elite");
        healths.write(entity, elite);
        assertThat(points(world, entity)).isEqualTo(9);
        assertThat(described(world, entity)).isEqualTo("elite:4");

        generated.points = 11;
        healths.add(entity, generated);
        assertThat(points(world, entity)).isEqualTo(11);
        assertThat(described(world, entity)).isEqualTo("knight:3");
    }

    @Test
    void readRejectsDeadProvisionalAndComponentLessEntities() {
        var positions = world.store(Position.class);
        var into = world.newValue(Position.class);
        var bare = world.create();
        var dead = world.create();
        world.add(dead, position(world, 1, 1));
        world.destroy(dead);

        assertThatThrownBy(() -> positions.read(dead, into))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not alive");
        assertThatThrownBy(() -> positions.read(provisional, into))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("provisional");
        assertThatThrownBy(() -> positions.read(bare, into))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lacks component " + Position.class.getName());
        assertThatThrownBy(() -> positions.write(bare, into)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> positions.add(provisional, into)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> positions.add(provisional)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> positions.remove(provisional)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> positions.add(dead)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void hasIsFalseForAStaleHandleAndRejectsAProvisionalOne() {
        var positions = world.store(Position.class);
        var entity = world.create();
        positions.add(entity);
        world.destroy(entity);
        var recycled = world.create();
        positions.add(recycled);

        assertThat(EntityRecords.index(recycled)).isEqualTo(EntityRecords.index(entity));
        assertThat(positions.has(entity)).isFalse();
        assertThat(positions.has(recycled)).isTrue();
        assertThatThrownBy(() -> positions.has(provisional)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theWorldRejectsProvisionalHandles() {
        for (var call : List.<Runnable>of(
                () -> world.destroy(provisional),
                () -> world.add(provisional, position(world, 0, 0)),
                () -> world.add(provisional, Position.class),
                () -> world.remove(provisional, Position.class),
                () -> world.has(provisional, Position.class),
                () -> world.isAlive(provisional))) {
            assertThatThrownBy(call::run)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("provisional");
        }
    }

    @Test
    void anImmediateAddOfAPresentComponentOverwritesItInPlace() {
        var positions = world.store(Position.class);
        var entity = world.create();
        positions.add(entity, position(world, 1, 2));
        positions.add(world.create(), position(world, 5, 6));
        var table = world.tableOf(entity);
        var row = world.rowOf(entity);

        positions.add(entity, position(world, 3, 4));
        assertThat(world.tableOf(entity)).isSameAs(table);
        assertThat(world.rowOf(entity)).isEqualTo(row);
        assertThat(x(world, entity)).isEqualTo(3f);

        positions.add(entity);
        world.add(entity, Position.class);
        assertThat(world.tableOf(entity)).isSameAs(table);
        assertThat(world.rowOf(entity)).isEqualTo(row);
        assertThat(x(world, entity)).isZero();
    }

    @Test
    void aThrowingOverwriteLeavesTheEntityAsItWas() {
        var positions = world.store(Position.class);
        var entity = world.create();
        positions.add(entity, position(world, 1, 2));
        var failure = new IllegalStateException("no y");
        var throwing = new WorldImplTest.OwnPosition() {
            @Override
            public float y() {
                throw failure;
            }
        };
        throwing.x(3);

        assertThatThrownBy(() -> positions.add(entity, throwing)).isSameAs(failure);
        assertThatThrownBy(() -> world.add(entity, throwing)).isSameAs(failure);

        assertThat(x(world, entity)).isEqualTo(1f);
        assertThat(y(world, entity)).isEqualTo(2f);
    }

    @Test
    void aPresentTagAddIsANoOp() {
        var frozen = world.store(Frozen.class);
        var entity = world.create();
        world.add(entity, Frozen.class);
        var table = world.tableOf(entity);
        var row = world.rowOf(entity);

        world.add(entity, Frozen.class);
        world.add(entity, new Frozen());
        world.add(entity, world.newValue(Frozen.class));
        frozen.add(entity);
        frozen.add(entity, new Frozen());

        assertThat(world.tableOf(entity)).isSameAs(table);
        assertThat(world.rowOf(entity)).isEqualTo(row);
        assertThat(frozen.has(entity)).isTrue();
    }

    @Test
    void tagsAreAddedWithAnyInstanceAndHaveNoColumns() {
        var entity = world.create();
        world.add(entity, new Frozen());
        world.add(entity, world.newValue(Enemy.class));
        world.add(entity, new Enemy() {});

        assertThat(world.has(entity, Frozen.class)).isTrue();
        assertThat(world.has(entity, Enemy.class)).isTrue();
        assertThat(world.newValue(Enemy.class)).isExactlyInstanceOf(EnemyImpl.class);
        assertThat(world.newValue(Frozen.class)).isExactlyInstanceOf(FrozenImpl.class);
        var tags = world.tableOf(entity);
        assertThat(tags.contains(id(world, Frozen.class))).isTrue();
        assertThat(tags.column(id(world, Enemy.class))).isZero();
        world.add(entity, position(world, 1, 2));
        var withPosition = world.tableOf(entity);
        assertThat(withPosition.column(id(world, Position.class))).isZero();
        assertThat(withPosition.floats(0)).hasSize(withPosition.capacity());
        assertThat(x(world, entity)).isEqualTo(1f);

        world.remove(entity, Frozen.class);
        world.store(Enemy.class).remove(entity);
        assertThat(world.has(entity, Frozen.class)).isFalse();
        assertThat(world.has(entity, Enemy.class)).isFalse();
        assertThat(x(world, entity)).isEqualTo(1f);
    }

    @Test
    void readAndWriteOnATagStoreCheckPresenceOnly() {
        var frozen = world.store(Frozen.class);
        var entity = world.create();
        var value = new Frozen();

        assertThatThrownBy(() -> frozen.read(entity, value))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lacks component " + Frozen.class.getName());
        assertThatThrownBy(() -> frozen.write(entity, value)).isInstanceOf(IllegalArgumentException.class);

        frozen.add(entity);
        frozen.read(entity, value);
        frozen.write(entity, value);

        assertThat(frozen.has(entity)).isTrue();
    }

    @Test
    void anAbsentRemoveIsANoOp() {
        var entity = world.create();
        world.add(entity, position(world, 1, 2));
        var table = world.tableOf(entity);

        world.store(Health.class).remove(entity);
        world.store(Frozen.class).remove(entity);
        world.remove(entity, Health.class);

        assertThat(world.tableOf(entity)).isSameAs(table);
    }

    @Test
    void aValueLessAddGivesTheDefaults() {
        var first = world.create();
        var second = world.create();

        world.add(first, Health.class);
        world.add(first, Position.class);
        world.store(Health.class).add(second);
        world.store(Position.class).add(second);

        for (var entity : new long[] {first, second}) {
            assertThat(points(world, entity)).isEqualTo(100);
            assertThat(described(world, entity)).isEqualTo(":0");
            assertThat(x(world, entity)).isZero();
        }
    }

    @Test
    void aValueLessWorldAddRejectsDeadProvisionalAndNonComponentArguments() {
        var dead = world.create();
        world.destroy(dead);
        var entity = world.create();

        assertThatThrownBy(() -> world.add(dead, Health.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not alive");
        assertThatThrownBy(() -> world.add(provisional, Health.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("provisional");
        assertThatThrownBy(() -> world.add(entity, String.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("java.lang.String");
        assertThatThrownBy(() -> world.add(entity, HealthImpl.class)).isInstanceOf(IllegalArgumentException.class);
        assertThat(world.tableOf(entity)).isSameAs(world.tables().root());
    }

    @Test
    @SuppressWarnings("NullAway")
    void rejectsNull() {
        var entity = world.create();
        world.add(entity, position(world, 1, 2));
        var positions = world.store(Position.class);
        Position none = null;

        assertThatThrownBy(() -> world.add(entity, (Class<?>) null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> world.store(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> positions.read(entity, none)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> positions.write(entity, none)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> positions.add(entity, none)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PositionStore(null, 0, false, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PositionStore(world.support(), -1, false, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void trimShrinksTablesAndKeepsThemAndTheirRows() {
        var positions = world.store(Position.class);
        var entities = new long[40];
        for (var i = 0; i < entities.length; i++) {
            entities[i] = world.create();
            positions.add(entities[i], position(world, i, 0));
        }
        for (var i = 1; i < entities.length; i++) {
            world.destroy(entities[i]);
        }
        var table = world.tableOf(entities[0]);
        var count = world.tables().count();
        assertThat(table.capacity()).isEqualTo(64);

        world.trim();

        assertThat(world.tables().count()).isEqualTo(count);
        assertThat(world.tableOf(entities[0])).isSameAs(table);
        assertThat(table.capacity()).isEqualTo(1);
        assertThat(world.tables().root().capacity()).isEqualTo(1);
        assertThat(x(world, entities[0])).isZero();
        for (var i = 1; i < 10; i++) {
            positions.add(world.create(), position(world, i, 0));
        }
        assertThat(table.size()).isEqualTo(10);
        assertThat(table.capacity()).isEqualTo(16);
        assertThat(world.tables().count()).isEqualTo(count);
    }
}
