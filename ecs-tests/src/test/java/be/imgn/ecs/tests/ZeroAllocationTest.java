package be.imgn.ecs.tests;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Query;
import be.imgn.ecs.Render;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.Readings.HealthReading;
import be.imgn.ecs.tests.Readings.PositionReading;
import be.imgn.ecs.tests.Readings.ShieldReading;
import be.imgn.ecs.tests.Readings.StaminaReading;
import be.imgn.ecs.tests.activation.Beacon;
import be.imgn.ecs.tests.activation.Elsewhere;
import be.imgn.ecs.tests.activation.Lamp;
import be.imgn.ecs.tests.activation.Log;
import be.imgn.ecs.tests.activation.Operator;
import be.imgn.ecs.tests.activation.Pulse;
import be.imgn.ecs.tests.activation.Relayed;
import be.imgn.ecs.tests.activation.Switched;
import be.imgn.ecs.tests.changes.Tallies;
import be.imgn.ecs.tests.changes.Tally;
import be.imgn.ecs.tests.changes.components.Meter;
import be.imgn.ecs.tests.components.Brain;
import be.imgn.ecs.tests.components.Burning;
import be.imgn.ecs.tests.components.Crate;
import be.imgn.ecs.tests.components.Dead;
import be.imgn.ecs.tests.components.Ember;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Frozen;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Hitbox;
import be.imgn.ecs.tests.components.Kindle;
import be.imgn.ecs.tests.components.Poisoned;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Previous;
import be.imgn.ecs.tests.components.Shield;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.ecs.tests.components.Spark;
import be.imgn.ecs.tests.components.Sprite;
import be.imgn.ecs.tests.components.Stamina;
import be.imgn.ecs.tests.components.Target;
import be.imgn.ecs.tests.components.Temperature;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.ecs.tests.kinds.Rhythm;
import be.imgn.ecs.tests.kinds.Steady;
import be.imgn.ecs.tests.observers.Cycle;
import be.imgn.ecs.tests.observers.Embers;
import be.imgn.ecs.tests.parallel.Busy;
import be.imgn.ecs.tests.parallel.Busywork;
import be.imgn.ecs.tests.parallel.components.Grain;
import be.imgn.ecs.tests.parallel.components.Mote;
import be.imgn.ecs.tests.relations.Genealogy;
import be.imgn.ecs.tests.relations.Kindred;
import be.imgn.ecs.tests.relations.Layout;
import be.imgn.ecs.tests.relations.components.Global;
import be.imgn.ecs.tests.relations.components.Local;
import be.imgn.ecs.tests.templates.Forge;
import be.imgn.ecs.tests.templates.Foundry;
import be.imgn.ecs.tests.templates.components.Shell;
import be.imgn.ecs.tests.values.Camera;
import be.imgn.ecs.tests.values.Cameras;
import be.imgn.ecs.tests.values.Dials;
import be.imgn.ecs.tests.values.FixedStep;
import be.imgn.ecs.tests.values.Frame;
import be.imgn.ecs.tests.values.Gauges;
import be.imgn.ecs.tests.values.Measure;
import be.imgn.ecs.tests.values.Pacer;
import be.imgn.ecs.tests.values.Probe;
import be.imgn.ecs.tests.values.Probes;
import be.imgn.ecs.tests.values.Scene;
import be.imgn.ecs.tests.values.Tempo;
import be.imgn.inject.Injector;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/// Ticks and between-tick churn allocate nothing once warmed up, counted exactly on this thread.
@Tag("loop-thread")
class ZeroAllocationTest {

    private static final int ENTITIES = 10_000;
    private static final int CHURN = 100;
    private static final int WARM_UP = 20_000;
    private static final int MEASURED = 2_000;
    private static final float DELTA = 1f / 60;
    private static final int RECHARGED = 1_000;
    private static final int DECAYING = 10_000;
    private static final int BEACONS = 100;
    private static final int CHASERS = 1_000;
    private static final int TRIMMED_AFTER = 100;
    private static final int CRATES = 1_000;
    private static final float STEADY_DELTA = 0.25f;
    private static final int SPRITES = 100;
    private static final int TALLIED = 1_000;
    private static final int OBSERVED = 100;
    private static final int MOTES = 4_096;
    private static final long PARKING_NANOS = 2_000_000;

    // The windows measured at most, and the pairs of readings taken at most to see the count agree with itself.
    private static final int ATTEMPTS = 3;

    // Runs a step through the warm-up, then returns the bytes this thread allocates over the measured runs. The JVM's
    // per-thread count is not exact under load (it was seen to move by 896 bytes between two readings in a row), so a
    // window that reads a non-zero count is measured again, up to ATTEMPTS windows in a row, and the smallest count is
    // kept: a step that allocates on every run allocates in every window and still fails.
    private static Measured allocatedBytes(Runnable step) {
        var threads = threads();
        for (var i = 0; i < WARM_UP; i++) {
            step.run();
        }
        var runs = WARM_UP;
        var smallest = Long.MAX_VALUE;
        for (var attempt = 0; attempt < ATTEMPTS && smallest != 0; attempt++) {
            var before = threads.getCurrentThreadAllocatedBytes();
            for (var i = 0; i < MEASURED; i++) {
                step.run();
            }
            smallest = Math.min(smallest, threads.getCurrentThreadAllocatedBytes() - before);
            runs += MEASURED;
        }
        return new Measured(smallest, runs);
    }

    // Measures the bytes each thread allocates over MEASURED runs of a step, after the caller's warm-up: up to ATTEMPTS
    // windows in a row, keeping the window whose sum is the smallest, the first one with a sum of zero. Returns the
    // per-thread bytes of that window, the last element being the runs taken.
    private static long[] allocatedBytes(ThreadMXBean threads, long[] ids, Runnable step) {
        // Allocated before any window, so the readings allocate nothing inside one.
        var kept = new long[ids.length + 1];
        var before = new long[ids.length];
        var after = new long[ids.length];
        var smallest = Long.MAX_VALUE;
        var runs = 0L;
        for (var attempt = 0; attempt < ATTEMPTS && smallest != 0; attempt++) {
            for (var i = 0; i < ids.length; i++) {
                before[i] = threads.getThreadAllocatedBytes(ids[i]);
            }
            for (var i = 0; i < MEASURED; i++) {
                step.run();
            }
            for (var i = 0; i < ids.length; i++) {
                after[i] = threads.getThreadAllocatedBytes(ids[i]);
            }
            var sum = 0L;
            for (var i = 0; i < ids.length; i++) {
                sum += after[i] - before[i];
            }
            runs += MEASURED;
            if (sum < smallest) {
                smallest = sum;
                for (var i = 0; i < ids.length; i++) {
                    kept[i] = after[i] - before[i];
                }
            }
        }
        kept[ids.length] = runs;
        return kept;
    }

    // The JVM's thread bean, checked to count each thread's allocations, with two consecutive readings agreeing within
    // ATTEMPTS pairs.
    private static ThreadMXBean threads() {
        var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        assertThat(threads.isThreadAllocatedMemorySupported()).isTrue();
        assertThat(threads.isThreadAllocatedMemoryEnabled()).isTrue();
        var drift = Long.MAX_VALUE;
        for (var attempt = 0; attempt < ATTEMPTS && drift != 0; attempt++) {
            var first = threads.getCurrentThreadAllocatedBytes();
            drift = threads.getCurrentThreadAllocatedBytes() - first;
        }
        assertThat(drift).as("allocation between two readings").isZero();
        return threads;
    }

    @Test
    void ticksAndChurnAllocateNothing() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var simulation = engine.systems(Simulation.class);
            var churn = new Churn(engine.world());

            var measured = allocatedBytes(() -> {
                simulation.tick(DELTA);
                churn.run();
            });

            assertThat(measured.bytes()).isZero();
            assertThat(engine.world().entityCount()).isEqualTo(ENTITIES);
            // Not vacuous: an entity created before the last tick has moved from where it was spawned.
            var slot = churn.movedSlot();
            engine.systems(Inspect.class).tick(0);
            assertThat(injector.getInstance(Readings.class)
                            .get(churn.entity(slot), PositionReading.class)
                            .x())
                    .isGreaterThan(slot);
        }
    }

    // Systems loading and storing a field through a VarHandle, and adds copying values through a VarHandle and
    // MethodHandles.
    @Test
    void handlesAllocateNothing() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var recharge = engine.systems(Recharge.class);
            var stamina = world.newValue(Stamina.class);
            stamina.train(5);
            stamina.current = 0;
            var shield = world.newValue(Shield.class);
            var entities = new long[RECHARGED];
            for (var i = 0; i < RECHARGED; i++) {
                entities[i] = world.create();
                world.add(entities[i], stamina);
                world.add(entities[i], shield);
            }
            // The first entity is never churned, so it shows what the ticks did.
            var next = new int[] {1};

            var measured = allocatedBytes(() -> {
                recharge.tick(DELTA);
                var entity = entities[next[0]];
                world.remove(entity, Stamina.class);
                world.remove(entity, Shield.class);
                world.add(entity, stamina);
                world.add(entity, shield);
                next[0] = next[0] % (RECHARGED - 1) + 1;
            });

            assertThat(measured.bytes()).isZero();
            // Not vacuous: the trained maximum came through the handles, and the shield charged.
            engine.systems(Inspect.class).tick(0);
            var readings = injector.getInstance(Readings.class);
            assertThat(readings.get(entities[0], StaminaReading.class))
                    .isEqualTo(new StaminaReading(Stamina.START + 5, Stamina.START + 5));
            assertThat(readings.get(entities[0], ShieldReading.class).level()).isPositive();
        }
    }

    // Decay and Respawn destroy and recreate 1 % of the decaying entities per tick through Commands and stores, Chase
    // reads its targets through a @Read store, and Reinforcements' @Flush applies the group's buffers mid-tick; between
    // ticks, every beacon goes through the typed-store and world adds and removes.
    @Test
    void commandsStoresAndTagsAllocateNothing() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var simulation = engine.systems(Simulation.class);
            var population = new Population(world);
            Runnable step = () -> {
                simulation.tick(DELTA);
                population.reshape();
            };
            // Trimming after a few runs shrinks tables the workload grew, which the warm-up then grows again.
            for (var i = 0; i < TRIMMED_AFTER; i++) {
                step.run();
            }
            world.trim();

            var measured = allocatedBytes(step);

            assertThat(measured.bytes()).isZero();
            assertThat(world.entityCount()).isEqualTo(DECAYING + BEACONS + CHASERS);
            population.assertWorked(engine, injector.getInstance(Readings.class));
        }
    }

    // The aspect and query systems in their groups (hurt, think, bury and collide in the simulation, drift in its own),
    // and between ticks a scan of a query built at setup, with a nested pooled cursor on each row (over the same query
    // on one row in a hundred), store reads at the cursors, and Frozen toggled on 1 % of the scanned entities through
    // world.commands() while it is open.
    @Test
    void aspectsAndQueriesAllocateNothing() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var simulation = engine.systems(Simulation.class);
            var drifting = engine.systems(Drifting.class);
            var afflicted = new Afflicted(world);
            var scan = new Scan(world);
            var steps = new int[1];
            var entities = world.entityCount();

            var measured = allocatedBytes(() -> {
                simulation.tick(DELTA);
                drifting.tick(DELTA);
                afflicted.bury();
                scan.run();
                steps[0]++;
            });

            assertThat(measured.bytes()).isZero();
            assertThat(world.entityCount()).isEqualTo(entities + Afflicted.DEAD);
            afflicted.assertWorked(steps[0]);
            scan.assertWorked();
        }
    }

    // The steady group: per-entity systems in three phases, a no-entity system, no-entity and per-entity interval
    // systems that fire on every second tick, constraints, and a flush point with nothing to apply.
    @Test
    void phasesIntervalsConstraintsAndFlushPointsAllocateNothing() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            for (var i = 0; i < CRATES; i++) {
                world.add(world.create(), world.newValue(Crate.class));
            }
            var steady = engine.systems(Steady.class);

            var measured = allocatedBytes(() -> steady.tick(STEADY_DELTA));

            assertThat(measured.bytes()).isZero();
            // Not vacuous: the no-entity system ran on every tick, the interval systems on every second one, and each
            // crate gained 2 per tick and lost 1 per firing.
            var rhythm = injector.getInstance(Rhythm.class);
            var ticks = measured.runs();
            assertThat(rhythm.counted()).isEqualTo(ticks);
            assertThat(rhythm.paced()).isEqualTo(ticks / 2);
            var total = 0L;
            for (var tick = 1L; tick <= ticks; tick++) {
                total += CRATES * (2 * tick - tick / 2);
            }
            assertThat(rhythm.total()).isEqualTo(total);
        }
    }

    // Handles and host handles toggled between ticks, systems toggling them through Commands, and own ticks of grouped
    // and standalone systems, interval ones included; every handle is looked up before the measured window.
    @Test
    void handlesActivationAndOwnTicksAllocateNothing() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var log = injector.getInstance(Log.class);
            var relayed = engine.systems(Relayed.class);
            var switched = engine.systems(Switched.class);
            var shine = engine.system(Lamp.class, "shine");
            var flash = engine.system(Lamp.class, "flash");
            var obey = engine.system(Operator.class, "obey");
            var solo = engine.system(Operator.class, "solo");
            var sometimes = engine.system(Operator.class, "sometimes");
            var beat = engine.system(Pulse.class, "beat");
            var lamp = switched.host(Lamp.class);
            var beacon = engine.systems(Elsewhere.class).host(Beacon.class);
            injector.getInstance(Operator.class).action(commands -> {
                commands.deactivate(obey);
                commands.activate(obey);
                commands.deactivate(beacon);
                commands.activate(beacon);
            });

            var measured = allocatedBytes(() -> {
                log.clear();
                shine.deactivate();
                shine.activate();
                lamp.deactivate();
                lamp.activate();
                relayed.tick(DELTA);
                switched.tick(DELTA);
                solo.tick(DELTA);
                flash.tick(DELTA);
                shine.tick(DELTA);
                sometimes.tick(STEADY_DELTA);
                beat.tick(STEADY_DELTA);
            });

            assertThat(measured.bytes()).isZero();
            // Not vacuous: the last run, an even one, ran every system, the interval ones included.
            assertThat(log.entries())
                    .containsExactly(
                            "Operator.order",
                            "Operator.obey",
                            "Lamp.warm",
                            "Lamp.shine",
                            "Operator.solo",
                            "Lamp.flash",
                            "Lamp.shine",
                            "Operator.sometimes",
                            "Pulse.beat");
            assertThat(obey.isActive()).isTrue();
            assertThat(beacon.isActive()).isTrue();
        }
    }

    /// Change detection: stamping write-backs through fields and accessors, a `@Changed` reader, a
    /// change-filtered `Query` parameter whose system writes `Health` through its store, a `@Flush` toggling
    /// two entities' `Body` and overwriting a third's before an `@Added` reader; between ticks, a
    /// `world.store` write and a `world.query` pass.
    @Test
    void changeDetectionAllocatesNothing() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var entities = new long[TALLIED];
            for (var i = 0; i < TALLIED; i++) {
                var entity = world.create();
                entities[i] = entity;
                world.add(entity, world.newValue(Meter.class));
                world.add(entity, world.newValue(Position.class));
                world.add(entity, world.newValue(Health.class));
            }
            var tallies = injector.getInstance(Tallies.class);
            tallies.targets(new long[] {entities[0], entities[1]}, entities[2], entities[3]);
            var tally = engine.systems(Tally.class);
            var healths = world.store(Health.class);
            var health = world.newValue(Health.class);
            var hurt = world.query(Aspect.with(Meter.class).changed(Health.class));
            var passed = new int[1];

            var measured = allocatedBytes(() -> {
                tally.tick(DELTA);
                healths.read(entities[4], health);
                health.points++;
                healths.write(entities[4], health);
                for (var cursor = hurt.cursor(); cursor.next(); ) {
                    passed[0]++;
                }
            });

            assertThat(measured.bytes()).isZero();
            // Not vacuous: every run stamped every meter and position, and each pass saw the two health writes.
            var runs = measured.runs();
            assertThat(tallies.meters()).isEqualTo(runs * TALLIED);
            assertThat(tallies.scanned()).isEqualTo(runs * TALLIED);
            assertThat(passed[0]).isEqualTo(2 * runs);
            // The first run adds three bodies; every other run after it adds the two toggled ones back.
            assertThat(tallies.bodies()).isEqualTo(3 + 2 * ((runs - 1) / 2));
            healths.read(entities[3], health);
            assertThat(health.points).isEqualTo(runs);
        }
    }

    /// Observers: every tick creations, additions consuming a provided value, removals captured and cascading into a
    /// second pass, and destructions all fire, as do the observed world and store calls between ticks.
    @Test
    void observersAllocateNothing() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var spark = world.newValue(Spark.class);
            spark.energy = 3;
            for (var i = 0; i < OBSERVED; i++) {
                world.add(world.create(), spark);
                world.add(world.create(), Ember.class);
            }
            var anchor = world.create();
            var kindles = world.store(Kindle.class);
            var cycle = engine.systems(Cycle.class);
            var embers = injector.getInstance(Embers.class);

            var measured = allocatedBytes(() -> {
                world.add(anchor, Kindle.class);
                kindles.remove(anchor);
                cycle.tick(DELTA);
            });

            assertThat(measured.bytes()).isZero();
            // Not vacuous: each event fired on every run, the removals cascaded into an ember, and the additions
            // heard every provided heat.
            var runs = measured.runs();
            var created = runs;
            var added = OBSERVED + runs;
            assertThat(embers.counts()).containsExactly(created, added, 3 * runs, runs, OBSERVED + runs, runs, runs);
            assertThat(world.entityCount()).isEqualTo(2 * OBSERVED + 1);
            assertThat(embers.heard()).isPositive();
        }
    }

    /// Provided values of every shape: primitive and reference values, a provider in an earlier phase and one in
    /// another group, standalone and grouped providers ticked on their own, and an interval provider, read by
    /// consumers over the sprite entities.
    @Test
    void providedValuesAllocateNothing() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var camera = new Camera(0, 0, SPRITES);
            injector.getInstance(Scene.class).activeCamera(camera);
            injector.getInstance(FixedStep.class).set(1, 0.5f);
            var entities = new long[SPRITES];
            for (var i = 0; i < SPRITES; i++) {
                var entity = world.create();
                entities[i] = entity;
                var position = world.newValue(Position.class);
                position.x(i);
                world.add(entity, position);
                world.add(entity, world.newValue(Previous.class));
                world.add(entity, world.newValue(Sprite.class));
            }
            var gauges = injector.getInstance(Gauges.class);
            var measure = engine.systems(Measure.class);
            var probe = engine.systems(Probe.class);
            var frame = engine.systems(Frame.class);
            var tempo = engine.systems(Tempo.class);
            var selectCamera = engine.system(Cameras.class, "selectCamera");
            var count = engine.system(Gauges.class, "count");

            var measured = allocatedBytes(() -> {
                gauges.values().countAlone(gauges.values().count() + 1);
                selectCamera.tick(0);
                count.tick(0);
                measure.tick(DELTA);
                probe.tick(DELTA);
                frame.tick(DELTA);
                tempo.tick(STEADY_DELTA);
            });

            assertThat(measured.bytes()).isZero();
            // Not vacuous: every consumer ran on every run and read the values provided in it.
            var runs = measured.runs();
            var probes = injector.getInstance(Probes.class).reading();
            var dials = injector.getInstance(Dials.class);
            assertThat(probes.count()).isEqualTo(runs);
            assertThat(probes.camera()).isSameAs(camera);
            assertThat(probes.alpha()).isEqualTo(0.5f);
            assertThat(probes.weather()).isSameAs(Gauges.CLEAR);
            assertThat(dials.same().count()).isEqualTo(runs);
            assertThat(dials.later().numberRuns()).isEqualTo(runs);
            assertThat(injector.getInstance(Pacer.class).heard()).isEqualTo(runs / 2);
            var sprite = world.newValue(Sprite.class);
            world.store(Sprite.class).read(entities[SPRITES - 1], sprite);
            assertThat(sprite.frame).isEqualTo(Math.round((SPRITES - 1) * 0.5f));
            assertThat(sprite.visible).isTrue();
        }
    }

    /// Relationships: every run re-targets a child between two roots between ticks, the transforms walk both
    /// hierarchies recursively, and a squad mustered in one buffer with provisional parents and prey is
    /// disbanded the next tick, its destruction cascading to its members and removing its hunter's prey,
    /// events the observers count.
    @Test
    void relationshipsAllocateNothing() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var first = relationNode(world, 1, 0);
            var second = relationNode(world, 0, 1);
            var child = relationNode(world, 2, 2);
            var leaf = relationNode(world, 3, 3);
            var childOf = new ChildOf();
            childOf.parent = first;
            world.add(child, childOf);
            childOf.parent = child;
            world.add(leaf, childOf);
            var layout = engine.systems(Layout.class);
            var kindred = engine.systems(Kindred.class);
            var parents = new long[] {first, second};
            var runs = new int[1];

            var measured = allocatedBytes(() -> {
                childOf.parent = parents[runs[0]++ & 1];
                world.add(child, childOf);
                layout.tick(DELTA);
                kindred.tick(DELTA);
            });

            assertThat(measured.bytes()).isZero();
            // Not vacuous: every squad but the last was disbanded, its hunter losing its prey, and the last run's
            // walk reached the leaf through the child's current parent.
            var total = measured.runs();
            var genealogy = injector.getInstance(Genealogy.class);
            assertThat(genealogy.fallen()).isEqualTo(total - 1);
            assertThat(genealogy.lost()).isEqualTo(total - 1);
            assertThat(world.entityCount()).isEqualTo(4 + Genealogy.MEMBERS + 2);
            var global = new Global();
            world.store(Global.class).read(leaf, global);
            var parent = parents[(total - 1) & 1];
            var local = new Local();
            world.store(Local.class).read(parent, local);
            assertThat(global.x).isEqualTo(local.x + 2 + 3);
            assertThat(global.y).isEqualTo(local.y + 2 + 3);
        }
    }

    private static long relationNode(World world, float x, float y) {
        var entity = world.create();
        var local = new Local();
        local.x = x;
        local.y = y;
        world.add(entity, local);
        world.add(entity, new Global());
        return entity;
    }

    /// Templates: every tick a system destroys the shells it spawned the tick before and records a batch of
    /// spawns through `commands.spawn`, each linked under an anchor by the template's relationship and
    /// overwritten per spawn, seen by a change-filtered system and by observers of every event; between ticks a
    /// shell is spawned through `world.spawn`, overwritten in place and destroyed.
    @Test
    void templatesAllocateNothing() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var foundry = injector.getInstance(Foundry.class);
            foundry.prepare(world);
            var shells = world.store(Shell.class);
            var forge = engine.systems(Forge.class);

            var measured = allocatedBytes(() -> {
                foundry.cast(world, shells);
                forge.tick(DELTA);
            });

            assertThat(measured.bytes()).isZero();
            // Not vacuous: every spawn and every destruction was observed, the change-filtered system saw each batch
            // with its per-spawn values, and the last batch is alive under the anchor.
            var runs = measured.runs();
            var batch = Foundry.BATCH;
            var spawned = runs * (batch + 1);
            var ended = runs + (runs - 1) * batch;
            assertThat(foundry.counts()).containsExactly((runs - 1) * batch, spawned, spawned, ended, ended);
            assertThat(foundry.calibers()).isEqualTo((runs - 1) * (long) (batch * (batch - 1) / 2));
            assertThat(world.entityCount()).isEqualTo(batch + 1);
        }
    }

    /// Milestone 11's workload on 3 workers from a recording factory: the parallel `@Busy` with a provided
    /// tick number, a `@Parallel` system recording a constant churn from rows that move between its chunks,
    /// a `@Parallel` system using a `Query`, a `@Changed` system, and a `@Flush` whose spawn an observer
    /// sees; then the sequential `@Render` holding a `@Parallel` system. Every tenth tick follows a 2 ms
    /// busy-wait, so the workers park and wake. The bytes the loop thread and every worker allocate over the
    /// measured ticks sum to exactly zero.
    @Test
    void workersAllocateNothing() {
        var factory = new RecordingFactory();
        var config = EngineConfig.defaults().workers(factory, 3);
        try (var injector = Injector.builder().bind(EngineConfig.class, config).build()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var mote = world.newValue(Mote.class);
            var grain = world.newValue(Grain.class);
            for (var i = 0; i < MOTES; i++) {
                var entity = world.create();
                mote.count(i);
                world.add(entity, mote);
                world.add(entity, grain);
            }
            var busywork = injector.getInstance(Busywork.class);
            busywork.rows(MOTES);
            var busy = engine.systems(Busy.class);
            var render = engine.systems(Render.class);
            Runnable step = new Runnable() {
                private int ticks;

                @Override
                public void run() {
                    if (++ticks % 10 == 0) {
                        var end = System.nanoTime() + PARKING_NANOS;
                        while (System.nanoTime() < end) {
                            Thread.onSpinWait();
                        }
                    }
                    busy.tick(DELTA);
                    render.tick(DELTA);
                }
            };
            for (var i = 0; i < WARM_UP; i++) {
                step.run();
            }
            var threads = threads();
            var participants = new ArrayList<Thread>(factory.threads());
            participants.add(Thread.currentThread());
            var ids = participants.stream().mapToLong(Thread::threadId).toArray();
            var counted =
                    LongStream.of(ids).map(threads::getThreadAllocatedBytes).toArray();
            var measured = allocatedBytes(threads, ids, step);

            assertThat(factory.threads()).hasSize(3);
            var total = 0L;
            for (var i = 0; i < ids.length; i++) {
                assertThat(measured[i])
                        .as("bytes allocated by %s", participants.get(i))
                        .isZero();
                total += measured[i];
            }
            assertThat(total).isZero();
            // Not vacuous: the churn left the population as it was, every glint was seen, the changed system saw the
            // counted rows, and the measurement read real threads.
            var runs = Math.toIntExact(WARM_UP + measured[ids.length]);
            assertThat(world.entityCount()).isEqualTo(MOTES);
            assertThat(busywork.glints()).isEqualTo(runs);
            assertThat(busywork.noticed()).isEqualTo(MOTES);
            assertThat(LongStream.of(counted).min().orElse(0)).isPositive();
        }
    }

    /// Two engines in one process, one injector each with two workers of its own, each ticked with
    /// Milestone 1's workload and churn on a loop thread of its own at the same time: neither loop
    /// thread nor any worker allocates.
    @Test
    void severalEnginesAllocateNothing() throws InterruptedException {
        var engines = 2;
        var workers = 2;
        var injectors = new ArrayList<Injector>();
        var failures = new ConcurrentLinkedQueue<Throwable>();
        var allocated = new long[engines];
        var counted = new long[engines];
        var populations = new int[engines];
        try {
            var loops = new ArrayList<Thread>();
            for (var i = 0; i < engines; i++) {
                var factory = new RecordingFactory();
                var config = EngineConfig.defaults().workers(factory, workers);
                var injector =
                        Injector.builder().bind(EngineConfig.class, config).build();
                injectors.add(injector);
                var engine = injector.getInstance(Engine.class);
                var simulation = engine.systems(Simulation.class);
                var churn = new Churn(engine.world());
                var ids = factory.threads().stream().mapToLong(Thread::threadId).toArray();
                assertThat(ids).hasSize(workers);
                var index = i;
                loops.add(Thread.ofPlatform()
                        .name("room-" + i)
                        .uncaughtExceptionHandler((thread, failure) -> failures.add(failure))
                        .unstarted(() -> {
                            var threads = threads();
                            for (var run = 0; run < WARM_UP; run++) {
                                simulation.tick(DELTA);
                                churn.run();
                            }
                            var participants = LongStream.concat(
                                            LongStream.of(ids),
                                            LongStream.of(Thread.currentThread().threadId()))
                                    .toArray();
                            counted[index] = LongStream.of(participants)
                                    .map(threads::getThreadAllocatedBytes)
                                    .min()
                                    .orElse(0);
                            var measured = allocatedBytes(threads, participants, () -> {
                                simulation.tick(DELTA);
                                churn.run();
                            });
                            var total = 0L;
                            for (var p = 0; p < participants.length; p++) {
                                total += measured[p];
                            }
                            allocated[index] = total;
                            populations[index] = engine.world().entityCount();
                        }));
            }
            loops.forEach(Thread::start);
            for (var loop : loops) {
                loop.join();
            }
        } finally {
            injectors.forEach(Injector::close);
        }

        assertThat(failures).isEmpty();
        assertThat(allocated).containsOnly(0);
        // Not vacuous: both workloads kept their population, and the measurement read real threads.
        assertThat(populations).containsOnly(ENTITIES);
        assertThat(LongStream.of(counted).min().orElse(0)).isPositive();
    }

    // The bytes a measured window allocated, and the runs of the step it took, warm-up and every window included.
    private record Measured(long bytes, int runs) {}

    /// Entities over four tables, `move`'s and `forget`'s, and the churn between ticks: each run destroys 100
    /// entities and creates 100 in their place (recycling their indices), then moves one entity out of a table and
    /// back, all on transitions the warm-up already took.
    private static final class Churn {

        // Slot i holds an entity of kind i % 4: {Position, Velocity}, {Position, Velocity, Target}, {Target} and
        // {Position, Velocity, Sprite}, so every table keeps its size.
        private static final int KINDS = 4;
        private static final int TARGETING = 1;

        private final World world;
        private final long[] entities = new long[ENTITIES];
        private final Position position;
        private final Velocity velocity;
        private final Target target;
        private final Sprite sprite;
        private int next;

        Churn(World world) {
            this.world = world;
            position = world.newValue(Position.class);
            velocity = world.newValue(Velocity.class);
            target = world.newValue(Target.class);
            sprite = world.newValue(Sprite.class);
            velocity.dx(1);
            velocity.dy(-1);
            for (var slot = 0; slot < ENTITIES; slot++) {
                entities[slot] = spawn(slot);
            }
        }

        // The first {Position, Velocity} slot from the oldest entity on: it was spawned at x = slot before a tick.
        int movedSlot() {
            return (next + KINDS - 1) / KINDS * KINDS % ENTITIES;
        }

        long entity(int slot) {
            return entities[slot];
        }

        void run() {
            for (var i = 0; i < CHURN; i++) {
                world.destroy(entities[next]);
                entities[next] = spawn(next);
                next = (next + 1) % ENTITIES;
            }
            var moved = entities[(next / KINDS) * KINDS + TARGETING];
            world.remove(moved, Target.class);
            world.add(moved, target);
        }

        private long spawn(int slot) {
            var entity = world.create();
            // Targets point a few slots ahead: some of those entities are destroyed by later runs, which forget sees.
            target.entity = entities[(slot + KINDS + 1) % ENTITIES];
            position.x(slot);
            switch (slot % KINDS) {
                case 0 -> add(entity, position, velocity);
                case TARGETING -> {
                    add(entity, position, velocity);
                    world.add(entity, target);
                }
                case 2 -> world.add(entity, target);
                default -> {
                    add(entity, position, velocity);
                    world.add(entity, sprite);
                }
            }
            return entity;
        }

        private void add(long entity, Position position, Velocity velocity) {
            world.add(entity, position);
            world.add(entity, velocity);
        }
    }

    /// The entities of the commands workload: decaying enemies with health spread over 1–100, so 1 % of them
    /// respawn per tick; beacons with a position only, which every run reshapes between ticks; and chasers, each
    /// targeting a beacon.
    private static final class Population {

        private static final int SPREAD = 100;
        private static final float BEACON_X = 50;

        private final World world;
        private final Store<Position> positions;
        private final Store<Enemy> enemies;
        private final Store<Velocity> velocities;
        private final Position position;
        private final long[] decaying = new long[DECAYING];
        private final long[] beacons = new long[BEACONS];
        private final long[] chasers = new long[CHASERS];

        Population(World world) {
            this.world = world;
            positions = world.store(Position.class);
            enemies = world.store(Enemy.class);
            velocities = world.store(Velocity.class);
            position = world.newValue(Position.class);
            var healths = world.store(Health.class);
            var health = new Health();
            for (var i = 0; i < DECAYING; i++) {
                decaying[i] = world.create();
                health.points = 1 + i % SPREAD;
                healths.add(decaying[i], health);
                positions.add(decaying[i], position);
                enemies.add(decaying[i]);
            }
            for (var i = 0; i < BEACONS; i++) {
                beacons[i] = world.create();
                positions.add(beacons[i], place(i));
            }
            var target = new Target();
            position.x(0);
            position.y(0);
            for (var i = 0; i < CHASERS; i++) {
                chasers[i] = world.create();
                target.entity = beacons[i % BEACONS];
                positions.add(chasers[i], position);
                world.add(chasers[i], target);
            }
        }

        void reshape() {
            for (var i = 0; i < BEACONS; i++) {
                var beacon = beacons[i];
                positions.remove(beacon);
                positions.add(beacon, place(i));
                positions.add(beacon, position);
                world.add(beacon, Enemy.class);
                enemies.remove(beacon);
                velocities.add(beacon);
                velocities.remove(beacon);
                world.add(beacon, Velocity.class);
                world.remove(beacon, Velocity.class);
            }
        }

        // Not vacuous: every decaying entity was respawned as an enemy at the origin, their health is spread as it
        // started, the chasers reached their beacons, and the beacons are back to a position only.
        void assertWorked(Engine engine, Readings readings) {
            assertThat(LongStream.of(decaying)).noneMatch(world::isAlive);
            readings.clear();
            engine.systems(Inspect.class).tick(0);
            var healths = readings.all(HealthReading.class);
            assertThat(healths).hasSize(DECAYING);
            assertThat(healths.values().stream().collect(groupingBy(HealthReading::points, counting())))
                    .hasSize(SPREAD)
                    .allSatisfy((points, count) -> assertThat(count).isEqualTo(DECAYING / SPREAD));
            assertThat(healths.keySet())
                    .allMatch(entity -> world.has(entity, Enemy.class))
                    .allMatch(entity ->
                            readings.get(entity, PositionReading.class).equals(new PositionReading(0, 0)));
            for (var i = 0; i < CHASERS; i++) {
                var chaser = readings.get(chasers[i], PositionReading.class);
                assertThat(chaser.x()).isCloseTo(BEACON_X, within(0.01f));
                assertThat(chaser.y()).isCloseTo(i % BEACONS, within(0.01f));
            }
            assertThat(LongStream.of(beacons))
                    .allMatch(positions::has)
                    .noneMatch(enemies::has)
                    .noneMatch(velocities::has);
        }

        // The place of a beacon; the position value is left there, so the overwriting add writes the same values.
        private Position place(int beacon) {
            position.x(BEACON_X);
            position.y(beacon);
            return position;
        }
    }

    /// The entities of the aspect systems, none of which dies: enemies burning or poisoned (hurt), thinkers (think),
    /// enemies within the reach of ten hitboxes (collide), drifters with and without a velocity (drift), and the
    /// dead created between ticks (bury).
    private static final class Afflicted {

        static final int DEAD = 10;

        private static final int EACH = 100;
        private static final int HITBOXES = 10;
        private static final int START = 1_000_000;
        private static final float ARENA = 1_000;

        private final World world;
        private final Store<Health> healths;
        private final Store<Brain> brains;
        private final Store<Position> positions;
        private final long[] hurt = new long[2 * EACH];
        private final long[] thinkers = new long[EACH];
        private final long[] targets = new long[EACH];
        private final long[] still = new long[EACH];
        private final long[] drifters = new long[EACH];

        Afflicted(World world) {
            this.world = world;
            healths = world.store(Health.class);
            brains = world.store(Brain.class);
            positions = world.store(Position.class);
            var health = new Health();
            health.points = START;
            var position = world.newValue(Position.class);
            var velocity = world.newValue(Velocity.class);
            velocity.dx(1);
            var hitbox = world.newValue(Hitbox.class);
            hitbox.radius(1);
            for (var i = 0; i < 2 * EACH; i++) {
                hurt[i] = world.create();
                healths.add(hurt[i], health);
                world.add(hurt[i], Enemy.class);
                world.add(hurt[i], i < EACH ? Burning.class : Poisoned.class);
            }
            position.x(1);
            for (var i = 0; i < EACH; i++) {
                thinkers[i] = world.create();
                world.add(thinkers[i], new Brain());
                positions.add(thinkers[i], position);
                world.add(thinkers[i], Enemy.class);
            }
            position.x(ARENA);
            position.y(ARENA);
            for (var i = 0; i < EACH; i++) {
                targets[i] = world.create();
                healths.add(targets[i], health);
                positions.add(targets[i], position);
                world.add(targets[i], Enemy.class);
            }
            for (var i = 0; i < HITBOXES; i++) {
                var hitter = world.create();
                positions.add(hitter, position);
                world.add(hitter, hitbox);
            }
            position.x(0);
            position.y(0);
            for (var i = 0; i < EACH; i++) {
                still[i] = world.create();
                positions.add(still[i], position);
                drifters[i] = world.create();
                positions.add(drifters[i], position);
                world.add(drifters[i], velocity);
            }
        }

        // Creates the dead that the next tick buries.
        void bury() {
            for (var i = 0; i < DEAD; i++) {
                world.add(world.create(), Dead.class);
            }
        }

        // Not vacuous: decay and hurt cost two points per tick, decay and the ten hitboxes eleven, every thinker
        // thought once per tick, and the drifters moved while the still entities did not.
        void assertWorked(int ticks) {
            var health = new Health();
            for (var entity : hurt) {
                healths.read(entity, health);
                assertThat(health.points).isEqualTo(START - 2 * ticks);
            }
            for (var entity : targets) {
                healths.read(entity, health);
                assertThat(health.points).isEqualTo(START - (1 + HITBOXES) * ticks);
            }
            var brain = new Brain();
            for (var entity : thinkers) {
                brains.read(entity, brain);
                assertThat(brain.state).isEqualTo(ticks);
            }
            var position = world.newValue(Position.class);
            for (var i = 0; i < EACH; i++) {
                positions.read(still[i], position);
                assertThat(position.x()).isZero();
                positions.read(drifters[i], position);
                assertThat(position.x()).isPositive();
            }
        }
    }

    /// Entities with a temperature, their index in degrees, scanned between ticks through a query built at setup:
    /// each row reads its temperature at the cursor and runs a nested pooled cursor over the hitboxes, one row in a
    /// hundred a second cursor of the same query (the second slot of its pool), and the scan toggles Frozen on a
    /// rotating 1 % of the entities through `world.commands()`, applied as it returns.
    private static final class Scan {

        private static final int SCANNED = 1_000;
        private static final int SHARE = 100;

        private final World world;
        private final Query bodies;
        private final Query hitboxes;
        private final Store<Temperature> temperatures;
        private final Store<Frozen> frozen;
        private final Temperature temperature;
        private final long[] entities = new long[SCANNED];
        private final boolean[] expected = new boolean[SCANNED];
        private long sum;
        private int inner;
        private int pairs;
        private int offset;

        Scan(World world) {
            this.world = world;
            bodies = world.query(Aspect.with(Temperature.class));
            hitboxes = world.query(Aspect.with(Hitbox.class));
            temperatures = world.store(Temperature.class);
            frozen = world.store(Frozen.class);
            temperature = world.newValue(Temperature.class);
            for (var i = 0; i < SCANNED; i++) {
                entities[i] = world.create();
                temperature.celsius(i);
                temperatures.add(entities[i], temperature);
            }
        }

        void run() {
            var commands = world.commands();
            sum = 0;
            inner = 0;
            pairs = 0;
            for (var cursor = bodies.cursor(); cursor.next(); ) {
                temperatures.read(cursor, temperature);
                var index = (int) temperature.celsius();
                sum += index;
                for (var hitbox = hitboxes.cursor(); hitbox.next(); ) {
                    inner++;
                }
                if (index % SHARE == 0) {
                    for (var other = bodies.cursor(); other.next(); ) {
                        pairs++;
                    }
                }
                if ((index + offset) % SHARE == 0) {
                    if (expected[index]) {
                        frozen.remove(commands, cursor.entity());
                    } else {
                        frozen.add(commands, cursor.entity());
                    }
                    expected[index] = !expected[index];
                }
            }
            offset++;
        }

        // Not vacuous: one more scan read every temperature, ran the inner cursor on each row and the same query's
        // second cursor on one row in a hundred, and the frozen
        // entities are those the scans toggled an odd number of times: after a whole number of rotations and one
        // more scan, 1 %.
        void assertWorked() {
            run();
            assertThat(sum).isEqualTo((long) SCANNED * (SCANNED - 1) / 2);
            assertThat(inner).isEqualTo(SCANNED * Afflicted.HITBOXES);
            assertThat(pairs).isEqualTo(SCANNED / SHARE * SCANNED);
            for (var i = 0; i < SCANNED; i++) {
                assertThat(frozen.has(entities[i])).isEqualTo(expected[i]);
            }
            assertThat(world.query(Aspect.with(Frozen.class)).count()).isEqualTo(SCANNED / SHARE);
        }
    }
}
