package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.parallel.Bodies;
import be.imgn.ecs.tests.parallel.Scene;
import be.imgn.ecs.tests.parallel.components.Elder;
import be.imgn.ecs.tests.parallel.components.Heat;
import be.imgn.ecs.tests.parallel.components.Marked;
import be.imgn.ecs.tests.parallel.components.Mass;
import be.imgn.ecs.tests.parallel.components.Speed;
import be.imgn.ecs.tests.parallel.components.Ttl;
import be.imgn.ecs.tests.parallel.components.Voltage;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/// Sequential equivalence (Milestone 11): the scene of `@Scene` yields after 500 ticks the same world with 0, 1, 3
/// and 7 workers, every handle and component value compared through stores, and, tick by tick, the same entities
/// seen by each `@Changed` system.
class SequentialEquivalenceTest {

    private static final int TICKS = 500;
    private static final int BODIES = 3_000;
    private static final long SEED = 20_261_208L;

    @Test
    void theSceneEndsTheSameWithZeroOneThreeAndSevenWorkers() {
        var sequential = run(0);
        assertThat(sequential.world()).hasSizeGreaterThan(BODIES / 10);
        for (var workers : new int[] {1, 3, 7}) {
            var parallel = run(workers);
            assertThat(parallel.world())
                    .as("the world with %s workers", workers)
                    .isEqualTo(sequential.world());
            assertThat(parallel.seen())
                    .as("@Changed sets with %s workers", workers)
                    .isEqualTo(sequential.seen());
            assertThat(parallel.events())
                    .as("observer events with %s workers", workers)
                    .isEqualTo(sequential.events());
        }
    }

    private static Outcome run(int workers) {
        var config = workers == 0
                ? EngineConfig.defaults()
                : EngineConfig.defaults().workers(new RecordingFactory(), workers);
        try (var injector = Injector.builder().bind(EngineConfig.class, config).build()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            populate(world);
            var bodies = injector.getInstance(Bodies.class);
            bodies.toggle(engine.system(Bodies.class, "cool"));
            var scene = engine.systems(Scene.class);
            var seen = new ArrayList<List<List<Long>>>();
            for (var tick = 0; tick < TICKS; tick++) {
                scene.tick(1f);
                seen.add(bodies.drainSeen());
            }
            return new Outcome(dump(world), seen, List.of(bodies.fallen(), bodies.unmarks(), bodies.census()));
        }
    }

    private static void populate(World world) {
        var random = new Random(SEED);
        var mass = world.newValue(Mass.class);
        var speed = world.newValue(Speed.class);
        var heat = world.newValue(Heat.class);
        var voltage = world.newValue(Voltage.class);
        var ttl = world.newValue(Ttl.class);
        for (var i = 0; i < BODIES; i++) {
            var body = world.create();
            mass.mass(0.5f + random.nextInt(10));
            world.add(body, mass);
            speed.speed(random.nextInt(5));
            world.add(body, speed);
            if (random.nextBoolean()) {
                heat.heat(random.nextInt(30));
                world.add(body, heat);
            }
            if (random.nextInt(3) == 0) {
                voltage.voltage(random.nextInt(100));
                world.add(body, voltage);
            }
            ttl.ttl(50 + random.nextInt(600));
            world.add(body, ttl);
        }
    }

    // Every entity with a scene component, by handle, with every value it holds.
    private static Map<Long, String> dump(World world) {
        var mass = world.newValue(Mass.class);
        var speed = world.newValue(Speed.class);
        var heat = world.newValue(Heat.class);
        var voltage = world.newValue(Voltage.class);
        var ttl = world.newValue(Ttl.class);
        var childOf = new ChildOf();
        var masses = world.store(Mass.class);
        var speeds = world.store(Speed.class);
        var heats = world.store(Heat.class);
        var voltages = world.store(Voltage.class);
        var ttls = world.store(Ttl.class);
        var parents = world.store(ChildOf.class);
        var marks = world.store(Marked.class);
        var elders = world.store(Elder.class);
        var aspect = Aspect.with()
                .withAny(Mass.class, Speed.class, Heat.class, Voltage.class, Ttl.class, Marked.class, Elder.class);
        var dump = new TreeMap<Long, String>();
        try (var cursor = world.query(aspect).cursor()) {
            while (cursor.next()) {
                var entity = cursor.entity();
                var values = new StringBuilder();
                if (masses.has(entity)) {
                    masses.read(entity, mass);
                    values.append(" mass=").append(Float.floatToRawIntBits(mass.mass()));
                }
                if (speeds.has(entity)) {
                    speeds.read(entity, speed);
                    values.append(" speed=").append(Float.floatToRawIntBits(speed.speed()));
                }
                if (heats.has(entity)) {
                    heats.read(entity, heat);
                    values.append(" heat=").append(heat.heat());
                }
                if (voltages.has(entity)) {
                    voltages.read(entity, voltage);
                    values.append(" voltage=").append(voltage.voltage());
                }
                if (ttls.has(entity)) {
                    ttls.read(entity, ttl);
                    values.append(" ttl=").append(ttl.ttl());
                }
                if (parents.has(entity)) {
                    parents.read(entity, childOf);
                    values.append(" parent=").append(childOf.parent);
                }
                values.append(marks.has(entity) ? " marked" : "").append(elders.has(entity) ? " elder" : "");
                dump.put(entity, values.toString());
            }
        }
        return dump;
    }

    private record Outcome(Map<Long, String> world, List<List<List<Long>>> seen, List<Object> events) {}
}
