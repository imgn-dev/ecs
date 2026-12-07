package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.Readings.ChargeReading;
import be.imgn.ecs.tests.Readings.InventoryReading;
import be.imgn.ecs.tests.Readings.MobReading;
import be.imgn.ecs.tests.Readings.PositionReading;
import be.imgn.ecs.tests.Readings.ShieldReading;
import be.imgn.ecs.tests.Readings.SpriteReading;
import be.imgn.ecs.tests.Readings.StaminaReading;
import be.imgn.ecs.tests.Readings.TargetReading;
import be.imgn.ecs.tests.components.$Charge$$Component;
import be.imgn.ecs.tests.components.Charge;
import be.imgn.ecs.tests.components.Inventory;
import be.imgn.ecs.tests.components.Item;
import be.imgn.ecs.tests.components.Layer;
import be.imgn.ecs.tests.components.Mob;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Shield;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.ecs.tests.components.Sprite;
import be.imgn.ecs.tests.components.Stamina;
import be.imgn.ecs.tests.components.Target;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// User components and hosts compiled by both processors, wired by inject and run by the engine.
class SystemsTest {

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Readings readings = injector.getInstance(Readings.class);

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void moveOverSeveralTables() {
        var plain = entity(position(1, 2), velocity(3, 4));
        var targeting = entity(position(5, 6), velocity(-1, 0.5f), world.newValue(Target.class));
        var drawn = entity(position(7, 8), velocity(0.25f, 1), world.newValue(Sprite.class));
        var still = entity(position(9, 10));

        engine.systems(Simulation.class).tick(0.5f);
        engine.systems(Simulation.class).tick(0.5f);
        inspect();

        assertThat(readings.get(plain, PositionReading.class)).isEqualTo(new PositionReading(4, 6));
        assertThat(readings.get(targeting, PositionReading.class)).isEqualTo(new PositionReading(4, 6.5f));
        assertThat(readings.get(drawn, PositionReading.class)).isEqualTo(new PositionReading(7.25f, 9));
        assertThat(readings.get(still, PositionReading.class)).isEqualTo(new PositionReading(9, 10));
    }

    @Test
    void forgetOverSeveralTables() {
        var alive = world.create();
        var dead = world.create();
        var self = world.create();
        world.add(self, target(self));
        var onAlive = entity(target(alive), position(0, 0));
        var onDead = entity(target(dead), world.newValue(Sprite.class));
        var onNone = entity(target(0L));
        world.destroy(dead);

        engine.systems(Simulation.class).tick(1);
        inspect();

        assertThat(readings.get(self, TargetReading.class).entity()).isZero();
        assertThat(readings.get(onAlive, TargetReading.class).entity()).isEqualTo(alive);
        assertThat(readings.get(onDead, TargetReading.class).entity()).isZero();
        assertThat(readings.get(onNone, TargetReading.class).entity()).isZero();
    }

    @Test
    void fieldsReachedDirectlyAndThroughVarHandles() {
        var regaining = world.newValue(Stamina.class);
        regaining.current = 4;
        var trained = world.newValue(Stamina.class);
        trained.train(5);
        trained.current = 14.5f;
        var first = entity(regaining);
        var second = entity(trained, position(0, 0));

        engine.systems(Upkeep.class).tick(2);
        inspect();

        assertThat(readings.get(first, StaminaReading.class)).isEqualTo(new StaminaReading(6, 10));
        assertThat(readings.get(second, StaminaReading.class)).isEqualTo(new StaminaReading(16, 16));
    }

    @Test
    void mixedAbstractClass() {
        var mob = entity(world.newValue(Mob.class), position(0, 0));

        engine.systems(Upkeep.class).tick(1);
        inspect();
        assertThat(readings.get(mob, MobReading.class)).isEqualTo(new MobReading(3, null, 2, "mob+", 3.5f));
        assertThat(readings.get(mob, PositionReading.class)).isEqualTo(new PositionReading(3.5f, 0));

        engine.systems(Upkeep.class).tick(1);
        inspect();
        assertThat(readings.get(mob, MobReading.class)).isEqualTo(new MobReading(4, Layer.UI, 3, "mob++", 6.5f));
        assertThat(readings.get(mob, PositionReading.class)).isEqualTo(new PositionReading(10, 0));
    }

    @Test
    void protectedAccessorsOfASupertypeInAnotherPackage() {
        var value = world.newValue(Shield.class);
        assertThat(value.level()).isZero();
        value.level(3);
        var generated = entity(value);
        var own = new OwnShield();
        own.level(1);
        var owned = entity(own);

        engine.systems(Upkeep.class).tick(2);
        inspect();

        assertThat(readings.get(generated, ShieldReading.class)).isEqualTo(new ShieldReading(3 + Shield.RECHARGE * 2));
        assertThat(readings.get(owned, ShieldReading.class)).isEqualTo(new ShieldReading(1 + Shield.RECHARGE * 2));
    }

    @Test
    void readFieldsAreNotWrittenBack() {
        var sprite = world.newValue(Sprite.class);
        sprite.frame = 7;
        sprite.name = "hero";
        var entity = entity(sprite, world.newValue(Target.class));

        engine.systems(Upkeep.class).tick(1);
        engine.systems(Upkeep.class).tick(1);
        inspect();

        assertThat(readings.get(entity, SpriteReading.class))
                .isEqualTo(new SpriteReading(Layer.WORLD, "hero", 7, true));
        assertThat(readings.get(entity, TargetReading.class).entity()).isEqualTo(7);
    }

    @Test
    void parameterizedAccessorPair() {
        var sword = List.of(new Item("sword"));
        var value = world.newValue(Inventory.class);
        value.items(sword);
        var carrying = entity(value);
        var empty = entity(world.newValue(Inventory.class));

        inspect();
        assertThat(readings.get(carrying, InventoryReading.class).items()).isSameAs(sword);
        assertThat(readings.get(empty, InventoryReading.class).items()).isNull();

        engine.systems(Upkeep.class).tick(1);
        engine.systems(Upkeep.class).tick(1);
        inspect();
        assertThat(readings.get(carrying, InventoryReading.class).items())
                .containsExactly(new Item("sword"), new Item("map"), new Item("map"));
        assertThat(readings.get(empty, InventoryReading.class).items())
                .containsExactly(new Item("map"), new Item("map"));
    }

    @Test
    void newValuesHoldTheDefaultsAndAddCopiesThem() {
        var position = world.newValue(Position.class);
        var sprite = world.newValue(Sprite.class);
        var target = world.newValue(Target.class);
        var stamina = world.newValue(Stamina.class);
        var mob = world.newValue(Mob.class);
        var shield = world.newValue(Shield.class);
        var inventory = world.newValue(Inventory.class);

        assertThat(List.of(position.x(), position.y())).containsExactly(0f, 0f);
        assertThat(new SpriteReading(sprite.layer, sprite.name, sprite.frame, sprite.visible))
                .isEqualTo(new SpriteReading(Layer.WORLD, "", 0, true));
        assertThat(target.entity).isZero();
        assertThat(new StaminaReading(stamina.current, stamina.maximum()))
                .isEqualTo(new StaminaReading(Stamina.START, Stamina.START));
        assertThat(new MobReading(mob.armor(), mob.kind(), mob.level(), mob.name, mob.speed()))
                .isEqualTo(new MobReading(Mob.START_ARMOR, null, 1, "mob", Mob.START_SPEED));
        assertThat(shield.level()).isZero();
        assertThat(inventory.items()).isNull();

        var entity = entity(position, sprite, target, stamina, mob, shield, inventory);
        inspect();

        assertThat(readings.get(entity, PositionReading.class)).isEqualTo(new PositionReading(0, 0));
        assertThat(readings.get(entity, SpriteReading.class)).isEqualTo(new SpriteReading(Layer.WORLD, "", 0, true));
        assertThat(readings.get(entity, TargetReading.class)).isEqualTo(new TargetReading(0L));
        assertThat(readings.get(entity, StaminaReading.class))
                .isEqualTo(new StaminaReading(Stamina.START, Stamina.START));
        assertThat(readings.get(entity, MobReading.class))
                .isEqualTo(new MobReading(Mob.START_ARMOR, null, 1, "mob", Mob.START_SPEED));
        assertThat(readings.get(entity, ShieldReading.class)).isEqualTo(new ShieldReading(0));
        assertThat(readings.get(entity, InventoryReading.class)).isEqualTo(new InventoryReading(null));
    }

    @Test
    void aStaticConstantIsNotStoredAndSetsTheDefault() {
        var charge = world.newValue(Charge.class);

        assertThat($Charge$$Component.LAYOUT).isEqualTo("F value INT int");
        assertThat(charge.value).isEqualTo(3);

        var entity = entity(charge);
        inspect();

        assertThat(readings.get(entity, ChargeReading.class)).isEqualTo(new ChargeReading(3));
    }

    @Test
    void entityIdIsTheEntityHandle() {
        var created = new ArrayList<Long>();
        for (var i = 0; i < 4; i++) {
            created.add(entity(target(i)));
        }
        world.destroy(created.getFirst());
        world.destroy(created.get(2));
        created.add(entity(target(10)));
        created.add(entity(target(20), position(0, 0)));

        inspect();

        var survivors = List.of(created.get(1), created.get(3), created.get(4), created.get(5));
        assertThat(survivors).allMatch(entity -> readings.has(entity, TargetReading.class));
        assertThat(created.get(4)).isNotIn(created.getFirst(), created.get(2));
        assertThat(readings.get(created.get(1), TargetReading.class).entity()).isEqualTo(1);
        assertThat(readings.get(created.get(3), TargetReading.class).entity()).isEqualTo(3);
        assertThat(readings.get(created.get(4), TargetReading.class).entity()).isEqualTo(10);
        assertThat(readings.get(created.get(5), TargetReading.class).entity()).isEqualTo(20);
        assertThat(readings.has(created.getFirst(), TargetReading.class)).isFalse();
        assertThat(readings.has(created.get(2), TargetReading.class)).isFalse();
    }

    @Test
    void groupsRunByHostBinaryNameThenDeclarationIndex() {
        entity(velocity(0, 0));

        engine.systems(Ordered.class).tick(1);

        assertThat(injector.getInstance(Journal.class).entries())
                .containsExactly("OrderA#omega", "OrderA$Nested#nested", "OrderB#zeta", "OrderB#alpha");
    }

    private void inspect() {
        readings.clear();
        engine.systems(Inspect.class).tick(0);
    }

    private long entity(Object... components) {
        var entity = world.create();
        for (var component : components) {
            world.add(entity, component);
        }
        return entity;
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

    private Target target(long entity) {
        var target = world.newValue(Target.class);
        target.entity = entity;
        return target;
    }

    /// The user's own implementation of `Shield`, whose `protected` accessors the value copy calls through handles.
    private static final class OwnShield extends Shield {
        private float strength;

        @Override
        protected float strength() {
            return strength;
        }

        @Override
        protected void strength(float strength) {
            this.strength = strength;
        }
    }
}
