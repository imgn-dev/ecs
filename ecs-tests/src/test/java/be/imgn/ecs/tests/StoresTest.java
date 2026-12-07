package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.Readings.MobReading;
import be.imgn.ecs.tests.Readings.PositionReading;
import be.imgn.ecs.tests.Readings.StaminaReading;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Layer;
import be.imgn.ecs.tests.components.Mob;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Shield;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.ecs.tests.components.Stamina;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// The generated stores between ticks, from `World.store`: values of every origin copied in and out through the
/// component's own members.
class StoresTest {

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    // The milestone's example between ticks.
    @Test
    void betweenTicks() {
        var simulation = engine.systems(Simulation.class);
        var positions = world.store(Position.class);
        var position = world.newValue(Position.class);
        var entity = world.create();
        position.x(1);
        position.y(2);
        var velocity = world.newValue(Velocity.class);
        velocity.dx(4);
        world.add(entity, velocity);

        positions.add(entity, position);
        position.x(3);
        positions.add(entity, position);
        world.add(entity, Enemy.class);
        simulation.tick(0.5f);

        assertThat(world.store(Position.class)).isSameAs(positions);
        assertThat(read(entity)).isEqualTo(new PositionReading(5, 2));
        assertThat(world.has(entity, Enemy.class)).isTrue();

        world.trim();
        simulation.tick(0.5f);

        assertThat(read(entity)).isEqualTo(new PositionReading(7, 2));
        assertThat(world.has(entity, Enemy.class)).isTrue();
        assertThat(world.has(entity, Velocity.class)).isTrue();
    }

    @Test
    void aWorldStoreUsedDuringATickThrows() {
        var entity = world.create();
        world.add(entity, Position.class);

        assertThatThrownBy(() -> engine.systems(Meddling.class).tick(1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("A store from World.store cannot be used during a tick; take it as a system parameter");

        // The failed tick left the world between ticks: its stores and structural calls work again.
        assertThat(world.store(Position.class).has(entity)).isTrue();
        world.destroy(entity);
        assertThat(world.entityCount()).isZero();
    }

    @Test
    void interfaceValuesOfEveryOrigin() {
        var positions = world.store(Position.class);
        var created = world.newValue(Position.class);
        created.x(1);
        created.y(2);
        var own = new Spot(3, 4);
        var first = world.create();
        var second = world.create();

        positions.add(first, created);
        positions.add(second, own);
        var into = new Spot();
        positions.read(first, into);
        assertThat(reading(into)).isEqualTo(new PositionReading(1, 2));
        var intoCreated = world.newValue(Position.class);
        positions.read(second, intoCreated);
        assertThat(reading(intoCreated)).isEqualTo(new PositionReading(3, 4));

        positions.write(first, own);
        positions.write(second, created);
        assertThat(read(first)).isEqualTo(new PositionReading(3, 4));
        assertThat(read(second)).isEqualTo(new PositionReading(1, 2));
    }

    @Test
    void classValuesOfEveryOrigin() {
        var healths = world.store(Health.class);
        var created = world.newValue(Health.class);
        created.points = 7;
        var constructed = new Health();
        constructed.points = 9;
        var first = world.create();
        var second = world.create();

        healths.add(first, created);
        healths.add(second, constructed);
        var into = new Health();
        healths.read(first, into);
        assertThat(into.points).isEqualTo(7);
        var intoCreated = world.newValue(Health.class);
        healths.read(second, intoCreated);
        assertThat(intoCreated.points).isEqualTo(9);

        healths.write(first, constructed);
        healths.write(second, created);
        healths.read(first, into);
        healths.read(second, intoCreated);
        assertThat(into.points).isEqualTo(9);
        assertThat(intoCreated.points).isEqualTo(7);
    }

    // Stamina's private field and Mob's private and package-private fields go through VarHandles, the protected
    // accessors of Shield's superclass through MethodHandles.
    @Test
    void membersReachedThroughHandles() {
        var entity = world.create();
        var stamina = world.newValue(Stamina.class);
        stamina.train(5);
        world.store(Stamina.class).add(entity, stamina);
        var mob = world.newValue(Mob.class);
        mob.kind(Layer.UI);
        mob.armor(6);
        mob.levelUp();
        world.store(Mob.class).add(entity, mob);
        var shield = new OwnShield();
        shield.level(2.5f);
        world.store(Shield.class).add(entity, shield);

        var staminaRead = world.newValue(Stamina.class);
        world.store(Stamina.class).read(entity, staminaRead);
        var mobRead = world.newValue(Mob.class);
        world.store(Mob.class).read(entity, mobRead);
        var shieldRead = world.newValue(Shield.class);
        world.store(Shield.class).read(entity, shieldRead);
        var ownRead = new OwnShield();
        world.store(Shield.class).read(entity, ownRead);

        assertThat(new StaminaReading(staminaRead.current, staminaRead.maximum()))
                .isEqualTo(new StaminaReading(Stamina.START + 5, Stamina.START + 5));
        assertThat(new MobReading(mobRead.armor(), mobRead.kind(), mobRead.level(), mobRead.name, mobRead.speed()))
                .isEqualTo(new MobReading(6, Layer.UI, 2, "mob", Mob.START_SPEED + 2));
        assertThat(shieldRead.level()).isEqualTo(2.5f);
        assertThat(ownRead.level()).isEqualTo(2.5f);
    }

    @Test
    void valueLessAddsGiveTheDefaults() {
        var staminas = world.store(Stamina.class);
        var velocities = world.store(Velocity.class);
        var entity = world.create();
        var trained = world.newValue(Stamina.class);
        trained.train(5);
        var moving = world.newValue(Velocity.class);
        moving.dx(1);
        moving.dy(2);
        var velocity = new OwnVelocity();

        staminas.add(entity);
        velocities.add(entity);
        assertThat(stamina(entity)).isEqualTo(new StaminaReading(Stamina.START, Stamina.START));
        velocities.read(entity, velocity);
        assertThat(velocity.dx).isZero();

        staminas.add(entity, trained);
        velocities.add(entity, moving);
        assertThat(stamina(entity)).isEqualTo(new StaminaReading(Stamina.START + 5, Stamina.START + 5));
        velocities.read(entity, velocity);
        assertThat(velocity.dy).isEqualTo(2);

        // A present component is overwritten with the defaults.
        staminas.add(entity);
        world.add(entity, Velocity.class);
        assertThat(stamina(entity)).isEqualTo(new StaminaReading(Stamina.START, Stamina.START));
        velocities.read(entity, velocity);
        assertThat(velocity.dx).isZero();
        assertThat(velocity.dy).isZero();
    }

    @Test
    void storesRejectWhatTheyCannotRead() {
        var healths = world.store(Health.class);
        var healthless = world.create();
        var dead = world.create();
        world.destroy(dead);
        var into = new Health();

        assertThatThrownBy(() -> healths.read(healthless, into))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Entity " + healthless + " lacks component " + Health.class.getName());
        assertThatThrownBy(() -> healths.write(healthless, into))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Entity " + healthless + " lacks component " + Health.class.getName());
        assertThatThrownBy(() -> healths.read(dead, into)).isInstanceOf(IllegalArgumentException.class);
        assertThat(healths.has(dead)).isFalse();
        assertThat(healths.has(healthless)).isFalse();
    }

    private PositionReading read(long entity) {
        var position = new Spot();
        world.store(Position.class).read(entity, position);
        return reading(position);
    }

    private StaminaReading stamina(long entity) {
        var stamina = world.newValue(Stamina.class);
        world.store(Stamina.class).read(entity, stamina);
        return new StaminaReading(stamina.current, stamina.maximum());
    }

    private static PositionReading reading(Position position) {
        return new PositionReading(position.x(), position.y());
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

    /// The user's own implementation of `Velocity`, whose fields the test reads directly.
    private static final class OwnVelocity implements Velocity {
        private float dx;
        private float dy;

        @Override
        public float dx() {
            return dx;
        }

        @Override
        public void dx(float dx) {
            this.dx = dx;
        }

        @Override
        public float dy() {
            return dy;
        }

        @Override
        public void dy(float dy) {
            this.dy = dy;
        }
    }
}
