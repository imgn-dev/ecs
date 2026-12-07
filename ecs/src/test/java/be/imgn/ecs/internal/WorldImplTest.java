package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Store;
import be.imgn.ecs.components.Health;
import be.imgn.ecs.components.HealthDescriptor;
import be.imgn.ecs.components.HealthImpl;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionDescriptor;
import be.imgn.ecs.components.PositionImpl;
import be.imgn.ecs.components.Velocity;
import be.imgn.ecs.components.VelocityDescriptor;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.Table;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WorldImplTest {

    private final WorldImpl world = world(new PositionDescriptor(), new VelocityDescriptor(), new HealthDescriptor());

    static WorldImpl world(ComponentDescriptor... descriptors) {
        return new WorldImpl(new LinkedHashSet<>(List.of(descriptors)), EngineConfig.defaults());
    }

    private Position position(float x, float y) {
        var position = world.newValue(Position.class);
        position.x(x);
        position.y(y);
        return position;
    }

    private float x(long entity) {
        var table = world.tableOf(entity);
        return table.floats(table.column(world.componentId(Position.class.getName())))[world.rowOf(entity)];
    }

    @Test
    void createsLiveEntities() {
        var first = world.create();
        var second = world.create();

        assertThat(first).isNotEqualTo(second).isNotZero();
        assertThat(world.isAlive(first)).isTrue();
        assertThat(world.entityCount()).isEqualTo(2);
    }

    @Test
    void destroysEntities() {
        var entity = world.create();
        world.add(entity, position(1, 2));

        world.destroy(entity);

        assertThat(world.isAlive(entity)).isFalse();
        assertThat(world.entityCount()).isZero();
        assertThat(world.has(entity, Position.class)).isFalse();
        assertThatThrownBy(() -> world.destroy(entity)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void addsAndRemovesComponents() {
        var entity = world.create();

        world.add(entity, position(1, 2));
        world.add(entity, world.newValue(Velocity.class));

        assertThat(world.has(entity, Position.class)).isTrue();
        assertThat(world.has(entity, Velocity.class)).isTrue();
        assertThat(world.has(entity, Health.class)).isFalse();
        assertThat(x(entity)).isEqualTo(1f);

        world.remove(entity, Velocity.class);

        assertThat(world.has(entity, Velocity.class)).isFalse();
        assertThat(world.has(entity, Position.class)).isTrue();
        assertThat(x(entity)).isEqualTo(1f);
    }

    @Test
    void removingAnAbsentComponentHasNoEffect() {
        var entity = world.create();
        world.add(entity, position(1, 2));
        var table = world.tableOf(entity);

        world.remove(entity, Velocity.class);

        assertThat(world.tableOf(entity)).isSameAs(table);
    }

    @Test
    void rejectsCallsOnDeadOrStaleEntities() {
        var entity = world.create();
        world.destroy(entity);
        var recycled = world.create();

        assertThat(EntityRecords.index(recycled)).isEqualTo(EntityRecords.index(entity));
        assertThat(world.isAlive(entity)).isFalse();
        assertThat(world.has(entity, Position.class)).isFalse();
        assertThatThrownBy(() -> world.add(entity, position(0, 0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not alive");
        assertThatThrownBy(() -> world.remove(entity, Position.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not alive");
        assertThatThrownBy(() -> world.destroy(0L)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void overwritesAComponentAlreadyPresentInPlace() {
        var entity = world.create();
        world.add(entity, position(1, 2));
        world.add(world.create(), position(5, 6));
        var table = world.tableOf(entity);
        var row = world.rowOf(entity);

        world.add(entity, position(3, 4));

        assertThat(world.tableOf(entity)).isSameAs(table);
        assertThat(world.rowOf(entity)).isEqualTo(row);
        assertThat(x(entity)).isEqualTo(3f);
    }

    @Test
    void rejectsClassesThatAreNotComponents() {
        var entity = world.create();

        assertThatThrownBy(() -> world.add(entity, "text"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("java.lang.String");
        assertThatThrownBy(() -> world.has(entity, String.class)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.remove(entity, String.class)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.newValue(String.class)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @SuppressWarnings("NullAway")
    void rejectsNull() {
        var entity = world.create();

        assertThatThrownBy(() -> world.add(entity, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> world.has(entity, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> world.remove(entity, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> world.newValue(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void aThrowingCopyLeavesTheEntityAsItWas() {
        var other = world.create();
        world.add(other, position(7, 8));
        world.add(other, world.newValue(Velocity.class));
        var entity = world.create();
        world.add(entity, world.newValue(Velocity.class));
        var table = world.tableOf(entity);
        var row = world.rowOf(entity);
        var target = world.tableOf(other);
        var failure = new IllegalStateException("no y");
        var throwing = new OwnPosition() {
            @Override
            public float y() {
                throw failure;
            }
        };

        assertThatThrownBy(() -> world.add(entity, throwing)).isSameAs(failure);

        assertThat(world.has(entity, Position.class)).isFalse();
        assertThat(world.tableOf(entity)).isSameAs(table);
        assertThat(world.rowOf(entity)).isEqualTo(row);
        assertThat(target.size()).isEqualTo(1);
        assertThat(x(other)).isEqualTo(7f);
        world.add(entity, position(1, 2));
        assertThat(world.tableOf(entity)).isSameAs(target);
        assertThat(x(entity)).isEqualTo(1f);
    }

    @Test
    void rejectsSubtypesWhereTheComponentTypeItselfIsRequired() {
        var entity = world.create();
        world.add(entity, new Elite());

        assertThatThrownBy(() -> world.has(entity, Elite.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(Health.class.getName());
        assertThatThrownBy(() -> world.remove(entity, Elite.class)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.newValue(HealthImpl.class)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void storesASubclassAsItsComponent() {
        var entity = world.create();
        var elite = new Elite();
        elite.points = 7;

        world.add(entity, elite);

        assertThat(world.has(entity, Health.class)).isTrue();
        var table = world.tableOf(entity);
        assertThat(table.ints(table.column(world.componentId(Health.class.getName())) + 1)[world.rowOf(entity)])
                .isEqualTo(7);
    }

    @Test
    void storesTheUsersOwnImplementation() {
        var entity = world.create();
        var own = new OwnPosition();
        own.x(5);

        world.add(entity, own);

        assertThat(world.has(entity, Position.class)).isTrue();
        assertThat(x(entity)).isEqualTo(5f);
    }

    @Test
    void rejectsAClassThatIsTwoComponents() {
        var entity = world.create();
        var both = new Both() {
            @Override
            public float x() {
                return 0;
            }

            @Override
            public void x(float x) {}

            @Override
            public float y() {
                return 0;
            }

            @Override
            public void y(float y) {}

            @Override
            public float dx() {
                return 0;
            }

            @Override
            public void dx(float dx) {}

            @Override
            public float dy() {
                return 0;
            }

            @Override
            public void dy(float dy) {}
        };

        assertThatThrownBy(() -> world.add(entity, both))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(Position.class.getName())
                .hasMessageContaining(Velocity.class.getName());
        assertThat(world.tableOf(entity)).isSameAs(world.tables().root());
    }

    @Test
    void newValueHoldsTheDefaultsAndAddStoresThem() {
        var position = world.newValue(Position.class);
        var health = world.newValue(Health.class);

        assertThat(position).isExactlyInstanceOf(PositionImpl.class);
        assertThat(position.x()).isZero();
        assertThat(health).isExactlyInstanceOf(HealthImpl.class);
        assertThat(health.points).isEqualTo(100);
        assertThat(health.describe()).isEqualTo(":0");
        assertThat(world.newValue(Health.class)).isNotSameAs(health);

        var entity = world.create();
        health.equip(4, "knight");
        world.add(entity, health);

        var table = world.tableOf(entity);
        var first = table.column(world.componentId(Health.class.getName()));
        var row = world.rowOf(entity);
        assertThat(table.ints(first)[row]).isEqualTo(4);
        assertThat(table.ints(first + 1)[row]).isEqualTo(100);
        assertThat(table.references(first + 2)[row]).isEqualTo("knight");
    }

    @Test
    void swapRemoveUpdatesTheMovedEntityRecord() {
        var entities = new ArrayList<Long>();
        for (var i = 0; i < 5; i++) {
            var entity = world.create();
            world.add(entity, position(i, 0));
            entities.add(entity);
        }

        world.destroy(entities.getFirst());
        world.remove(entities.get(1), Position.class);

        for (var i = 2; i < 5; i++) {
            assertThat(x(entities.get(i))).isEqualTo(i);
        }
        var table = world.tableOf(entities.get(4));
        assertThat(table.entities()[world.rowOf(entities.get(4))]).isEqualTo(entities.get(4));
        assertThat(table.size()).isEqualTo(3);
    }

    @Test
    void aRepeatedTransitionReusesTheCachedTarget() {
        var first = world.create();
        world.add(first, position(1, 1));
        var tables = world.tables().count();
        var root = world.tables().root();
        var positionId = world.componentId(Position.class.getName());

        var second = world.create();
        world.add(second, position(2, 2));

        assertThat(world.tables().count()).isEqualTo(tables);
        assertThat(world.tableOf(second)).isSameAs(world.tableOf(first));
        assertThat(root.addTarget(positionId)).isEqualTo(world.tableOf(first).id());

        world.remove(second, Position.class);
        world.remove(first, Position.class);

        assertThat(world.tableOf(first)).isSameAs(root);
        assertThat(world.tables().count()).isEqualTo(tables);
    }

    @Test
    void componentIdsDoNotDependOnSetOrder() {
        var forward = world(new PositionDescriptor(), new VelocityDescriptor(), new HealthDescriptor());
        var backward = world(new HealthDescriptor(), new VelocityDescriptor(), new PositionDescriptor());

        for (var type : List.of(Health.class, Position.class, Velocity.class)) {
            assertThat(backward.componentId(type.getName())).isEqualTo(forward.componentId(type.getName()));
        }
        assertThat(forward.componentId(Health.class.getName())).isZero();
        assertThat(forward.componentId(Velocity.class.getName())).isEqualTo(2);
        assertThat(forward.componentId("a.Missing")).isEqualTo(-1);
        assertThat(forward.componentCount()).isEqualTo(3);
    }

    @Test
    void constructionCreatesEachDefaultInstanceOnce() {
        var counting = new CountingDescriptor();
        var registered = new CountingDescriptor();

        var built = world(counting, new PositionDescriptor());
        var registry = new ComponentRegistry(Set.of(registered, new PositionDescriptor()));

        assertThat(counting.created).hasSize(1);
        assertThat(registered.created).hasSize(1);
        assertThat(registry.type(registry.id(Counted.class.getName())).defaultInstance())
                .isSameAs(registered.created.getFirst());
        assertThat(built.newValue(Counted.class)).isNotSameAs(counting.created.getFirst());
        assertThat(counting.created).hasSize(2);
    }

    @Test
    void aThrowingComponentConstructorFailsConstruction() {
        var failure = new IllegalStateException("zero is not a valid value");
        var throwing = new CountingDescriptor() {
            @Override
            public Object newValue() {
                throw failure;
            }
        };

        assertThatThrownBy(() -> world(new PositionDescriptor(), throwing)).isSameAs(failure);
    }

    @Test
    void rejectsTwoDescriptorsOfOneComponent() {
        assertThatThrownBy(() -> world(new PositionDescriptor(), new PositionDescriptor()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(Position.class.getName());
    }

    /// A descriptor of a component `Counted` that records the values it creates.
    static class CountingDescriptor extends ComponentDescriptor {
        private final List<Object> created = new ArrayList<>();

        CountingDescriptor() {
            super(Counted.class, ColumnKind.INT);
        }

        @Override
        public long layoutHash() {
            return 0x5eed000000000009L;
        }

        @Override
        public Object newValue() {
            var value = new Counted();
            created.add(value);
            return value;
        }

        @Override
        public void copyIn(Object value, Table table, int column, int row) {
            table.ints(column)[row] = ((Counted) value).count;
        }

        @Override
        public void copyOut(Table table, int column, int row, Object into) {
            ((Counted) into).count = table.ints(column)[row];
        }

        @Override
        public Store<?> newStore(StoreSupport support, int componentId) {
            throw new UnsupportedOperationException("Counted has no store");
        }

        @Override
        public Object[] newReferenceColumn(int column, int capacity) {
            throw new IllegalArgumentException("Not a reference column: " + column);
        }
    }

    /// The component of `CountingDescriptor`.
    static final class Counted {
        private int count;
    }

    /// The user's own implementation of a component interface.
    static class OwnPosition implements Position {
        private float x;
        private float y;

        @Override
        public float x() {
            return x;
        }

        @Override
        public void x(float x) {
            this.x = x;
        }

        @Override
        public float y() {
            return y;
        }

        @Override
        public void y(float y) {
            this.y = y;
        }
    }

    /// A subclass of a component class.
    static final class Elite extends Health {}

    /// A class that is two components at once.
    abstract static class Both implements Position, Velocity {}
}
