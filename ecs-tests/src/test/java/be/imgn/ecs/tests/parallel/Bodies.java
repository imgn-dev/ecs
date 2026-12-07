package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Activatable;
import be.imgn.ecs.Changed;
import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Interval;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnDestroy;
import be.imgn.ecs.OnRemove;
import be.imgn.ecs.Parallel;
import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.Template;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.parallel.components.Elder;
import be.imgn.ecs.tests.parallel.components.Heat;
import be.imgn.ecs.tests.parallel.components.Marked;
import be.imgn.ecs.tests.parallel.components.Mass;
import be.imgn.ecs.tests.parallel.components.Speed;
import be.imgn.ecs.tests.parallel.components.Ttl;
import be.imgn.ecs.tests.parallel.components.Voltage;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/// The sequential-equivalence scene of `@Scene`: `@Parallel` systems (one with a `Query`), interval systems,
/// commands (create, destroy, add, remove, spawn, activate), a provided value, `@Changed` systems, a `ChildOf`
/// hierarchy whose parents' destruction cascades, observers and a `@Flush`. Every system writes only components and
/// buffers, so its result does not depend on the thread that runs it; the `@Changed` systems each fill a list of
/// their own, which the test takes after every tick.
@Singleton
public final class Bodies {

    private static final int ELDER_TTL = 17;
    private static final int CHILD_TTL = 1_000;
    private static final int SPAWN_TTL = 40;
    private static final int HOT = 20;
    private static final int DISCHARGE = 500;
    private static final int TOGGLE_EVERY = 7;

    private final Template body;
    private final Mass mass;
    private final Ttl ttl;
    private final ChildOf childOf = new ChildOf();
    private final List<Long> heatSeen = new ArrayList<>();
    private final List<Long> speedSeen = new ArrayList<>();
    private final List<Long> fallen = new ArrayList<>();
    private final List<Integer> census = new ArrayList<>();
    private final List<Long> unmarks = new ArrayList<>();
    private int pressures;
    private int toggles;
    private @Nullable Activatable toggled;

    /// Creates the host, with the template its spawner uses.
    ///
    /// @param world the world
    @Inject
    public Bodies(World world) {
        mass = world.newValue(Mass.class);
        ttl = world.newValue(Ttl.class);
        var speed = world.newValue(Speed.class);
        var heat = world.newValue(Heat.class);
        var voltage = world.newValue(Voltage.class);
        var lifetime = world.newValue(Ttl.class);
        var weight = world.newValue(Mass.class);
        weight.mass(1.5f);
        lifetime.ttl(SPAWN_TTL);
        body = world.template()
                .with(weight)
                .with(speed)
                .with(heat)
                .with(voltage)
                .with(lifetime)
                .build();
    }

    /// Sets the system the scene deactivates and reactivates through its buffer every few ticks.
    ///
    /// @param toggled the system's handle
    public void toggle(Activatable toggled) {
        this.toggled = toggled;
    }

    /// Returns and forgets the entities each `@Changed` system saw since the last call, the heat watcher's then the
    /// speed watcher's, each sorted.
    ///
    /// @return the two lists
    public List<List<Long>> drainSeen() {
        var seen = List.of(
                heatSeen.stream().sorted().toList(), speedSeen.stream().sorted().toList());
        heatSeen.clear();
        speedSeen.clear();
        return seen;
    }

    /// Returns the elders whose destruction the observer saw, in order.
    ///
    /// @return a copy of the list
    public List<Long> fallen() {
        return List.copyOf(fallen);
    }

    /// Returns the entities whose mark the removal observer saw go, in order.
    ///
    /// @return a copy of the list
    public List<Long> unmarks() {
        return List.copyOf(unmarks);
    }

    /// Returns the entity counts the census saw.
    ///
    /// @return a copy of the list
    public List<Integer> census() {
        return List.copyOf(census);
    }

    @Scene
    @Interval(3f)
    void seed(Commands commands, Store<Mass> masses, Store<Ttl> ttls, Store<Elder> elders, Store<ChildOf> children) {
        var elder = commands.create();
        mass.mass(2f);
        masses.add(commands, elder, mass);
        ttl.ttl(ELDER_TTL);
        ttls.add(commands, elder, ttl);
        elders.add(commands, elder);
        for (var i = 0; i < 2; i++) {
            var child = commands.create();
            mass.mass(1f + i);
            masses.add(commands, child, mass);
            ttl.ttl(CHILD_TTL);
            ttls.add(commands, child, ttl);
            childOf.parent = elder;
            children.add(commands, child, childOf);
        }
        commands.spawn(body);
    }

    @Scene
    @Pressure
    float pressure() {
        pressures++;
        return (pressures % 5) * 0.5f;
    }

    @Scene
    @Parallel
    void accelerate(Speed speed, @Read Mass mass, @Pressure float pressure) {
        speed.speed(speed.speed() + pressure / mass.mass());
    }

    @Scene
    @Parallel
    void drag(Speed speed) {
        speed.speed(speed.speed() * 0.99f);
    }

    @Scene
    @Parallel
    void warm(Heat heat, @Read Speed speed) {
        heat.heat(heat.heat() + (int) speed.speed() % 7);
    }

    @Scene
    @Parallel
    void weigh(Mass mass, @Read Voltage voltage) {
        mass.mass(mass.mass() + voltage.voltage() * 0.0001f);
    }

    @Scene
    @Parallel
    void age(Ttl ttl, @EntityId long entity, Commands commands) {
        ttl.ttl(ttl.ttl() - 1);
        if (ttl.ttl() <= 0) {
            commands.destroy(entity);
        }
    }

    @Scene
    @Parallel
    void voltage(Voltage voltage, @With(Marked.class) Query marked) {
        voltage.voltage(voltage.voltage() + marked.count());
    }

    @Scene
    void mark(@Read Heat heat, @EntityId long entity, Commands commands, Store<Marked> marks) {
        if (heat.heat() > HOT && !marks.has(entity)) {
            marks.add(commands, entity);
        }
    }

    @Scene
    @With(Marked.class)
    void discharge(Voltage voltage, @EntityId long entity, Commands commands, Store<Marked> marks) {
        if (voltage.voltage() > DISCHARGE) {
            marks.remove(commands, entity);
            voltage.voltage(0);
        }
    }

    @Scene
    @Parallel
    @Interval(2f)
    void cool(Heat heat) {
        heat.heat(heat.heat() - 3);
    }

    @Scene
    void toggler(Commands commands) {
        var system = toggled;
        if (system != null && ++toggles % TOGGLE_EVERY == 0) {
            if (system.isActive()) {
                commands.deactivate(system);
            } else {
                commands.activate(system);
            }
        }
    }

    @Scene
    @Flush
    void settle() {}

    @Scene
    @Changed(Heat.class)
    void watchHeat(@Read Heat heat, @EntityId long entity) {
        heatSeen.add(entity);
    }

    @Scene
    @Changed(Speed.class)
    void watchSpeed(@Read Speed speed, @EntityId long entity) {
        speedSeen.add(entity);
    }

    @Scene
    @Interval(5f)
    void count(World world) {
        census.add(world.entityCount());
    }

    @OnAdd(Marked.class)
    void marked(Heat heat) {
        heat.heat(heat.heat() - 5);
    }

    @OnRemove(Marked.class)
    void unmarked(@Read Voltage voltage, @EntityId long entity) {
        unmarks.add(entity);
    }

    @OnDestroy
    @With(Elder.class)
    void fell(@EntityId long entity) {
        fallen.add(entity);
    }
}
