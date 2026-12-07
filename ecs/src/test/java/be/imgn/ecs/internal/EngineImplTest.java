package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.components.Health;
import be.imgn.ecs.components.HealthDescriptor;
import be.imgn.ecs.components.Inventory;
import be.imgn.ecs.components.InventoryDescriptor;
import be.imgn.ecs.components.Item;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionDescriptor;
import be.imgn.ecs.components.Velocity;
import be.imgn.ecs.components.VelocityDescriptor;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.systems.Contribution;
import be.imgn.ecs.systems.HealSystem;
import be.imgn.ecs.systems.Healing;
import be.imgn.ecs.systems.LookSystem;
import be.imgn.ecs.systems.Looting;
import be.imgn.ecs.systems.MoveSystem;
import be.imgn.ecs.systems.Movement;
import be.imgn.ecs.systems.ScriptedSystem;
import be.imgn.ecs.systems.Simulation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EngineImplTest {

    private static final String SIMULATION = Simulation.class.getName();
    private static final String POSITION = Position.class.getName();

    private final WorldImpl world = WorldImplTest.world(
            new PositionDescriptor(), new VelocityDescriptor(), new HealthDescriptor(), new InventoryDescriptor());
    private final List<String> log = new ArrayList<>();

    /// A group no system uses.
    @Target(ElementType.METHOD)
    @interface Unused {}

    private static EngineImpl engine(WorldImpl world, SystemContribution... contributions) {
        return new EngineImpl(
                world, new LinkedHashSet<>(List.of(contributions)), Set.of(), Set.of(), EngineConfig.defaults());
    }

    private ScriptedSystem scripted(String host, String method, int index, String group) {
        return new ScriptedSystem(new SystemInfo(host, method, index, group, POSITION), log);
    }

    private static MoveSystem move(EngineContext context) {
        return new MoveSystem(
                new SystemInfo(Movement.class.getName(), "move", 0, SIMULATION, POSITION, Velocity.class.getName()),
                new Movement(),
                context.componentId(POSITION),
                context.componentId(Velocity.class.getName()));
    }

    private long spawn(float x, float dx, Object... others) {
        var entity = world.create();
        var position = world.newValue(Position.class);
        position.x(x);
        world.add(entity, position);
        var velocity = world.newValue(Velocity.class);
        velocity.dx(dx);
        world.add(entity, velocity);
        for (var other : others) {
            world.add(entity, other);
        }
        return entity;
    }

    private float x(long entity) {
        var table = world.tableOf(entity);
        return table.floats(table.column(world.componentId(POSITION)))[world.rowOf(entity)];
    }

    @Test
    void buildsWithEmptySets() {
        var empty = WorldImplTest.world();
        var engine = engine(empty);

        engine.systems(Simulation.class).tick(1f);

        assertThat(engine.world()).isSameAs(empty);
        assertThat(empty.create()).isNotZero();
    }

    @Test
    void failsNamingTheComponentAndTheSystemWhenADescriptorIsMissing() {
        var partial = WorldImplTest.world(new PositionDescriptor());

        assertThatThrownBy(() -> engine(partial, new Contribution(context -> new GeneratedSystem[] {move(context)})))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(Velocity.class.getName())
                .hasMessageContaining(Movement.class.getName() + "#move");
    }

    @Test
    void runsSystemsOverEveryMatchingTable() {
        var plain = spawn(1, 2);
        var healthy = spawn(10, 1, new Health());
        var other = world.create();
        world.add(other, world.newValue(Position.class));
        var engine = engine(world, new Contribution(context -> new GeneratedSystem[] {move(context)}));

        engine.systems(Simulation.class).tick(0.5f);

        assertThat(x(plain)).isEqualTo(2f);
        assertThat(x(healthy)).isEqualTo(10.5f);
        assertThat(x(other)).isZero();
    }

    @Test
    void matchesTablesCreatedBeforeBuildAtBuildAndLaterOnesOnCreation() {
        spawn(0, 0);
        var systems = new ArrayList<MoveSystem>();
        var engine = engine(world, new Contribution(context -> {
            systems.add(move(context));
            return systems.toArray(GeneratedSystem[]::new);
        }));
        var system = systems.getFirst();
        assertThat(system.tableCount()).isEqualTo(1);

        var later = spawn(1, 1, new Health());
        spawn(2, 2, new Health());
        var unmatched = world.create();
        world.add(unmatched, new Health());

        assertThat(system.tableCount()).isEqualTo(2);
        engine.systems(Simulation.class).tick(1f);
        assertThat(x(later)).isEqualTo(2f);
    }

    @Test
    void ordersAGroupByHostThenDeclarationIndex() {
        world.add(world.create(), world.newValue(Position.class));
        var engine = engine(
                world,
                new Contribution(context -> new GeneratedSystem[] {
                    scripted("b.Host", "second", 1, SIMULATION), scripted("b.Host", "first", 0, SIMULATION)
                }),
                new Contribution(context -> new GeneratedSystem[] {
                    scripted("a.Host", "z", 3, SIMULATION), scripted("c.Other", "other", 0, "c.Group")
                }),
                new Contribution(context -> new GeneratedSystem[] {scripted("a.Host$Nested", "a", 0, SIMULATION)}));

        engine.systems(Simulation.class).tick(1f);

        assertThat(log).containsExactly("a.Host#z", "a.Host$Nested#a", "b.Host#first", "b.Host#second");
    }

    @Test
    void anUnknownKeyGivesAnEmptyGroup() {
        var engine = engine(
                world, new Contribution(context -> new GeneratedSystem[] {scripted("a.Host", "m", 0, SIMULATION)}));
        world.add(world.create(), world.newValue(Position.class));

        var unused = engine.systems(Unused.class);
        unused.tick(1f);

        assertThat(log).isEmpty();
        assertThat(engine.systems(Unused.class)).isSameAs(unused);
        assertThat(engine.systems(Simulation.class)).isSameAs(engine.systems(Simulation.class));
    }

    @Test
    void rejectsATickInsideATick() {
        var system = scripted("a.Host", "m", 0, SIMULATION);
        var engine = engine(world, new Contribution(context -> new GeneratedSystem[] {system}));
        var group = engine.systems(Simulation.class);
        var inner = new ArrayList<Throwable>();
        system.step(() -> {
            inner.add(catchThrowable(() -> group.tick(1f)));
            inner.add(catchThrowable(() -> engine.systems(Unused.class).tick(1f)));
            inner.add(catchThrowable(() -> group.tick(Float.NaN)));
        });

        group.tick(1f);

        assertThat(inner.get(0)).isInstanceOf(IllegalStateException.class);
        assertThat(inner.get(1)).isInstanceOf(IllegalStateException.class);
        assertThat(inner.get(2)).isInstanceOf(IllegalArgumentException.class);
        assertThat(log).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(floats = {-1f, -0.001f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY})
    void rejectsAnInvalidDelta(float delta) {
        var group = engine(world).systems(Simulation.class);

        assertThatThrownBy(() -> group.tick(delta))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("delta");
    }

    @Test
    void acceptsZeroAndTheLargestDelta() {
        var group = engine(world).systems(Simulation.class);

        group.tick(0f);
        group.tick(Float.MAX_VALUE);

        assertThat(log).isEmpty();
    }

    @Test
    void aThrowingSystemStopsTheTickAndTheNextTickRunsNormally() {
        var failing = scripted("a.Host", "fail", 0, SIMULATION);
        var after = scripted("b.Host", "after", 0, SIMULATION);
        var engine = engine(world, new Contribution(context -> new GeneratedSystem[] {failing, after}));
        world.add(world.create(), world.newValue(Position.class));
        var group = engine.systems(Simulation.class);
        var error = new AssertionError("boom");
        failing.step(() -> {
            throw error;
        });

        assertThat(catchThrowable(() -> group.tick(1f))).isSameAs(error);
        assertThat(log).containsExactly("a.Host#fail");

        failing.step(() -> {});
        group.tick(1f);

        assertThat(log).containsExactly("a.Host#fail", "a.Host#fail", "b.Host#after");
    }

    @Test
    void writesFieldsBackThroughVarHandles() {
        var health = world.newValue(Health.class);
        health.equip(3, "guard");
        var entity = world.create();
        world.add(entity, health);
        var healing = new Healing();
        var engine = engine(world, new Contribution(context -> new GeneratedSystem[] {
            new HealSystem(
                    new SystemInfo(Healing.class.getName(), "heal", 0, SIMULATION, Health.class.getName()),
                    healing,
                    context.componentId(Health.class.getName()))
        }));

        engine.systems(Simulation.class).tick(1f);
        engine.systems(Simulation.class).tick(1f);

        assertThat(healing.seen()).containsExactly(entity + "=guard:3", entity + "=guard:3");
        var table = world.tableOf(entity);
        assertThat(table.ints(table.column(world.componentId(Health.class.getName())) + 1)[world.rowOf(entity)])
                .isEqualTo(102);
    }

    @Test
    void aParameterizedFieldRoundTripsThroughAddAndASystem() {
        var items = List.of(new Item("sword"));
        var inventory = new Inventory();
        inventory.replace(items);
        var entity = world.create();
        world.add(entity, inventory);
        for (var i = 0; i < 20; i++) {
            world.add(world.create(), new Inventory());
        }
        var looting = new Looting();
        var engine = engine(world, new Contribution(context -> new GeneratedSystem[] {
            new LookSystem(
                    new SystemInfo(Looting.class.getName(), "look", 0, SIMULATION, Inventory.class.getName()),
                    looting,
                    context.componentId(Inventory.class.getName()))
        }));

        engine.systems(Simulation.class).tick(1f);

        assertThat(looting.seen().get(world.rowOf(entity))).isSameAs(items);
        var table = world.tableOf(entity);
        assertThat(table.references(table.column(world.componentId(Inventory.class.getName()))))
                .isExactlyInstanceOf(List[].class);
    }

    @Test
    void contributionsSeeTheWorld() {
        var seen = new ArrayList<Object>();
        engine(world, new Contribution(context -> {
            seen.add(context.world());
            return new GeneratedSystem[0];
        }));

        assertThat(seen).containsExactly(world);
    }
}
