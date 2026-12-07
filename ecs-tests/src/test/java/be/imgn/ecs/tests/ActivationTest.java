package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.Standalone;
import be.imgn.ecs.SystemHandle;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.activation.Beacon;
import be.imgn.ecs.tests.activation.Counted;
import be.imgn.ecs.tests.activation.Elsewhere;
import be.imgn.ecs.tests.activation.Gated;
import be.imgn.ecs.tests.activation.Lamp;
import be.imgn.ecs.tests.activation.Log;
import be.imgn.ecs.tests.activation.Operator;
import be.imgn.ecs.tests.activation.Pulse;
import be.imgn.ecs.tests.activation.Relayed;
import be.imgn.ecs.tests.activation.ShuffleA;
import be.imgn.ecs.tests.activation.ShuffleB;
import be.imgn.ecs.tests.activation.ShuffleC;
import be.imgn.ecs.tests.activation.Shuffled;
import be.imgn.ecs.tests.activation.Switched;
import be.imgn.ecs.tests.components.Crate;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// System handles, host handles and a system's own tick: lookups, activation between ticks and through `Commands`,
/// standalone systems, and the defined order kept under any subset of inactive systems.
class ActivationTest {

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Log log = injector.getInstance(Log.class);
    private final Operator operator = injector.getInstance(Operator.class);

    @AfterEach
    void close() {
        injector.close();
    }

    // Lookups.

    @Test
    void aGroupedSystemsHandleNamesItsGroupAndItsSingletonHost() {
        var shine = engine.system(Lamp.class, "shine");

        assertThat(shine.bean()).isSameAs(injector.getInstance(Lamp.class));
        assertThat(shine.group()).containsSame(engine.systems(Switched.class));
        assertThat(engine.system(Lamp.class, "warm").group()).containsSame(engine.systems(Switched.class));
        assertThat(engine.system(Lamp.class, "glow").group()).containsSame(engine.systems(Elsewhere.class));
        assertThat(shine.isActive()).isTrue();
    }

    @Test
    void aStandaloneSystemsHandleHasNoGroup() {
        var flash = engine.system(Lamp.class, "flash");

        assertThat(flash.group()).isEmpty();
        assertThat(flash.bean()).isSameAs(injector.getInstance(Lamp.class));

        flash.tick(1);

        assertThat(log.entries()).containsExactly("Lamp.flash");
    }

    // An unscoped host: its systems share the instance their contribution got, which is not one injected elsewhere.
    @Test
    void theSystemsOfAnUnscopedHostShareOneInstance() {
        var blink = engine.system(Beacon.class, "blink").bean();

        assertThat(engine.system(Beacon.class, "pulse").bean()).isSameAs(blink);
        assertThat(injector.getInstance(Beacon.class)).isNotSameAs(blink);
    }

    @Test
    void anOverrideBindingASubclassMakesItsInstanceTheBean() {
        var bright = new BrightBeacon(new Log());
        try (var overridden = Injectors.builder().bind(Beacon.class, bright).build()) {
            var other = overridden.getInstance(Engine.class);

            assertThat(other.system(Beacon.class, "blink").bean()).isSameAs(bright);
            assertThat(other.system(Beacon.class, "pulse").bean()).isSameAs(bright);
            // The handle's class is the system's host, never the bean's class.
            assertThatThrownBy(() -> other.system(BrightBeacon.class, "blink"))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void anUnknownHostOrMethodThrows() {
        assertThatThrownBy(() -> engine.system(Log.class, "add"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No system " + Log.class.getName() + "#add");
        assertThatThrownBy(() -> engine.system(Lamp.class, "dim"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No system " + Lamp.class.getName() + "#dim");
    }

    @Test
    void hasSystemAnswersWithoutThrowing() {
        assertThat(engine.hasSystem(Lamp.class, "shine")).isTrue();
        assertThat(engine.hasSystem(Lamp.class, "flash")).isTrue();
        assertThat(engine.hasSystem(Lamp.class, "dim")).isFalse();
        assertThat(engine.hasSystem(Log.class, "add")).isFalse();
    }

    @Test
    void aLookupWithASubclassOfTheHostThrows() {
        assertThatThrownBy(() -> engine.system(BrightBeacon.class, "blink"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aHostHandleOfAClassWithNoSystemInTheGroupThrows() {
        assertThatThrownBy(() -> engine.systems(Switched.class).host(Beacon.class))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.systems(Elsewhere.class).host(Operator.class))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(engine.systems(Elsewhere.class).host(Lamp.class).bean()).isSameAs(injector.getInstance(Lamp.class));
    }

    @Test
    void lookupsFromASystemDuringATickSucceed() {
        var found = new ArrayList<SystemHandle<?>>();
        operator.action(commands -> {
            found.add(engine.system(Lamp.class, "shine"));
            found.add(engine.system(Operator.class, "obey"));
            assertThat(engine.hasSystem(Lamp.class, "flash")).isTrue();
        });

        engine.systems(Relayed.class).tick(1);

        assertThat(found).hasSize(2);
        assertThat(found.get(0).bean()).isSameAs(injector.getInstance(Lamp.class));
    }

    @Test
    void engineSystemsOfStandaloneThrows() {
        assertThatThrownBy(() -> engine.systems(Standalone.class)).isInstanceOf(IllegalArgumentException.class);
    }

    // Activation between ticks.

    @Test
    void deactivatingAndActivatingTakeEffectOnTheNextTick() {
        var switched = engine.systems(Switched.class);
        var shine = engine.system(Lamp.class, "shine");

        shine.deactivate();
        switched.tick(1);

        assertThat(shine.isActive()).isFalse();
        assertThat(log.entries()).containsExactly("Lamp.warm");

        log.clear();
        shine.activate();
        switched.tick(1);

        assertThat(shine.isActive()).isTrue();
        assertThat(log.entries()).containsExactly("Lamp.warm", "Lamp.shine");
    }

    @Test
    void handlesToggleWhileACursorOpenedBetweenTicksIsOpen() {
        world.add(world.create(), world.newValue(Crate.class));
        var shine = engine.system(Lamp.class, "shine");
        var host = engine.systems(Switched.class).host(Lamp.class);

        try (var cursor = world.query(Aspect.with(Crate.class)).cursor()) {
            assertThat(cursor.next()).isTrue();
            shine.deactivate();
            host.deactivate();
            host.activate();
            shine.deactivate();
        }
        engine.systems(Switched.class).tick(1);

        assertThat(log.entries()).containsExactly("Lamp.warm");
    }

    @Test
    void aHostHandleTogglesEverySystemOfItsHostInItsGroupOnly() {
        var host = engine.systems(Switched.class).host(Lamp.class);

        host.deactivate();

        assertThat(host.isActive()).isFalse();
        assertThat(engine.system(Lamp.class, "warm").isActive()).isFalse();
        assertThat(engine.system(Lamp.class, "shine").isActive()).isFalse();
        assertThat(engine.system(Lamp.class, "glow").isActive()).isTrue();
        assertThat(engine.system(Lamp.class, "flash").isActive()).isTrue();

        engine.systems(Switched.class).tick(1);
        engine.systems(Elsewhere.class).tick(1);

        assertThat(log.entries()).containsExactly("Beacon.blink", "Lamp.glow");

        log.clear();
        host.activate();
        engine.systems(Switched.class).tick(1);

        assertThat(host.isActive()).isTrue();
        assertThat(log.entries()).containsExactly("Lamp.warm", "Lamp.shine");
    }

    // Activation during a tick.

    @Test
    void aHandlesToggleFromASystemThrows() {
        var shine = engine.system(Lamp.class, "shine");
        operator.action(commands -> shine.deactivate());

        assertThatThrownBy(() -> engine.systems(Relayed.class).tick(1)).isInstanceOf(IllegalStateException.class);
        assertThat(shine.isActive()).isTrue();

        var host = engine.systems(Switched.class).host(Lamp.class);
        operator.action(commands -> host.activate());

        assertThatThrownBy(() -> engine.systems(Relayed.class).tick(1)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aHandlesToggleFromASystemsOwnTickThrows() {
        var shine = engine.system(Lamp.class, "shine");
        operator.action(commands -> shine.deactivate());

        assertThatThrownBy(() -> engine.system(Operator.class, "solo").tick(1))
                .isInstanceOf(IllegalStateException.class);
        assertThat(shine.isActive()).isTrue();
    }

    // Recorded in the first system and applied at the end of the tick, the deactivation lets the later system run once.
    @Test
    void aRecordedDeactivationOfALaterSystemLetsItRunThisTick() {
        var obey = engine.system(Operator.class, "obey");
        operator.action(commands -> commands.deactivate(obey));
        operator.check(() -> assertThat(obey.isActive()).isTrue());
        var relayed = engine.systems(Relayed.class);

        relayed.tick(1);

        assertThat(log.entries()).containsExactly("Operator.order", "Operator.obey");
        assertThat(obey.isActive()).isFalse();

        log.clear();
        operator.action(commands -> {});
        relayed.tick(1);

        assertThat(log.entries()).containsExactly("Operator.order");
    }

    @Test
    void aFlushPointBetweenStopsTheDeactivatedSystemThisTick() {
        var comply = engine.system(Operator.class, "comply");
        operator.action(commands -> commands.deactivate(comply));

        engine.systems(Gated.class).tick(1);

        assertThat(log.entries()).containsExactly("Operator.command", "Operator.gate");
        assertThat(comply.isActive()).isFalse();
    }

    @Test
    void aDeactivatedFlushSystemStillAppliesTheCommandsRecordedBeforeIt() {
        engine.system(Operator.class, "gate").deactivate();
        operator.action(commands -> commands.create());

        engine.systems(Gated.class).tick(1);

        assertThat(log.entries()).containsExactly("Operator.command", "Operator.comply");
        assertThat(operator.seen()).isEqualTo(1);
    }

    @Test
    void aRecordedActivationOfAnotherGroupsOrAStandaloneSystemAppliesAtTheFlush() {
        var shine = engine.system(Lamp.class, "shine");
        var flash = engine.system(Lamp.class, "flash");
        var host = engine.systems(Elsewhere.class).host(Beacon.class);
        shine.deactivate();
        flash.deactivate();
        host.deactivate();
        operator.action(commands -> {
            commands.activate(shine);
            commands.activate(flash);
            commands.activate(host);
        });
        operator.check(() -> {
            assertThat(shine.isActive()).isFalse();
            assertThat(flash.isActive()).isFalse();
            assertThat(host.isActive()).isFalse();
        });

        engine.systems(Relayed.class).tick(1);

        assertThat(log.entries()).containsExactly("Operator.order", "Operator.obey");
        assertThat(shine.isActive()).isTrue();
        assertThat(flash.isActive()).isTrue();
        assertThat(host.isActive()).isTrue();
    }

    @Test
    void activationRecordedInOrderAppliesInOrder() {
        var shine = engine.system(Lamp.class, "shine");
        var host = engine.systems(Switched.class).host(Lamp.class);
        operator.action(commands -> {
            commands.deactivate(host);
            commands.activate(shine);
            commands.activate(shine);
            commands.deactivate(shine);
        });

        engine.systems(Relayed.class).tick(1);

        assertThat(shine.isActive()).isFalse();
        assertThat(engine.system(Lamp.class, "warm").isActive()).isFalse();
    }

    @Test
    void aThrowingSystemDiscardsItsActivationOperations() {
        var shine = engine.system(Lamp.class, "shine");
        operator.action(commands -> {
            commands.deactivate(shine);
            throw new IllegalStateException("boom");
        });

        assertThatThrownBy(() -> engine.systems(Relayed.class).tick(1)).hasMessage("boom");
        assertThat(shine.isActive()).isTrue();

        operator.action(commands -> {});
        engine.systems(Relayed.class).tick(1);

        assertThat(shine.isActive()).isTrue();
    }

    @Test
    void aWorldCommandsDeactivationWithACursorOpenAppliesAtTheLastClose() {
        world.add(world.create(), world.newValue(Crate.class));
        var shine = engine.system(Lamp.class, "shine");
        var query = world.query(Aspect.with(Crate.class));

        var outer = query.cursor();
        assertThat(outer.next()).isTrue();
        var inner = query.cursor();
        assertThat(inner.next()).isTrue();
        world.commands().deactivate(shine);

        assertThat(shine.isActive()).isTrue();

        inner.close();

        assertThat(shine.isActive()).isTrue();

        outer.close();

        assertThat(shine.isActive()).isFalse();
    }

    // Interval systems.

    // 0.3 accumulated, then five ticks inactive: the run at the next 0.3 tick shows the accumulator was kept, neither
    // fed nor reset.
    @Test
    void anIntervalSystemResumesWithTheAccumulatorItHad() {
        var counted = engine.systems(Counted.class);
        var beat = engine.system(Pulse.class, "beat");

        counted.tick(0.3f);
        beat.deactivate();
        for (var i = 0; i < 5; i++) {
            counted.tick(0.3f);
        }

        assertThat(log.entries()).isEmpty();

        beat.activate();
        counted.tick(0.3f);

        assertThat(log.entries()).containsExactly("Pulse.beat");
    }

    @Test
    void anIntervalSystemsOwnTickAndItsGroupsTickFeedOneAccumulator() {
        var counted = engine.systems(Counted.class);
        var beat = engine.system(Pulse.class, "beat");

        counted.tick(0.3f);
        assertThat(log.size()).isZero();

        beat.tick(0.3f);
        assertThat(log.size()).isOne();

        beat.tick(0.3f);
        assertThat(log.size()).isOne();

        counted.tick(0.3f);
        assertThat(log.size()).isEqualTo(2);
    }

    // A system's own tick.

    @Test
    void anOwnTickRunsOnceAndAppliesItsCommandsAtItsEnd() {
        var solo = engine.system(Operator.class, "solo");
        operator.action(commands -> {
            commands.create();
            assertThat(world.entityCount()).isZero();
        });

        solo.tick(1);

        assertThat(log.entries()).containsExactly("Operator.solo");
        assertThat(world.entityCount()).isOne();
    }

    @Test
    void anIntervalSystemsOwnTickRunsZeroTimesOrOnce() {
        var sometimes = engine.system(Operator.class, "sometimes");

        sometimes.tick(0.3f);
        assertThat(log.size()).isZero();

        sometimes.tick(0.3f);
        assertThat(log.size()).isOne();

        sometimes.tick(10);
        assertThat(log.size()).isEqualTo(2);
    }

    @Test
    void anOwnTickDoesNothingWhileInactive() {
        var solo = engine.system(Operator.class, "solo");
        solo.deactivate();

        solo.tick(1);

        assertThat(log.entries()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(floats = {-1, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY})
    void anOwnTickWithABadDeltaThrowsEvenWhileInactive(float delta) {
        var solo = engine.system(Operator.class, "solo");

        assertThatThrownBy(() -> solo.tick(delta)).isInstanceOf(IllegalArgumentException.class);

        solo.deactivate();

        assertThatThrownBy(() -> solo.tick(delta)).isInstanceOf(IllegalArgumentException.class);
        assertThat(log.entries()).isEmpty();
    }

    @Test
    void anOwnTickInsideAnotherTickThrows() {
        var solo = engine.system(Operator.class, "solo");
        var shine = engine.system(Lamp.class, "shine");
        operator.action(commands -> shine.tick(1));

        assertThatThrownBy(() -> engine.systems(Relayed.class).tick(1)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> solo.tick(1)).isInstanceOf(IllegalStateException.class);
        assertThat(log.entries()).containsExactly("Operator.order", "Operator.solo");
    }

    @Test
    void anOwnTickWhileACursorOpenedBetweenTicksIsOpenThrows() {
        world.add(world.create(), world.newValue(Crate.class));
        var solo = engine.system(Operator.class, "solo");

        try (var cursor = world.query(Aspect.with(Crate.class)).cursor()) {
            assertThat(cursor.next()).isTrue();

            assertThatThrownBy(() -> solo.tick(1)).isInstanceOf(IllegalStateException.class);
        }
        assertThat(log.entries()).isEmpty();
    }

    @Test
    void structuralCallsFromAnOwnTickThrow() {
        var solo = engine.system(Operator.class, "solo");
        var entity = world.create();

        operator.action(commands -> world.create());
        assertThatThrownBy(() -> solo.tick(1)).isInstanceOf(IllegalStateException.class);

        operator.action(commands -> world.destroy(entity));
        assertThatThrownBy(() -> solo.tick(1)).isInstanceOf(IllegalStateException.class);

        operator.action(commands -> world.add(entity, Crate.class));
        assertThatThrownBy(() -> solo.tick(1)).isInstanceOf(IllegalStateException.class);

        operator.action(commands -> world.store(Crate.class).add(entity));
        assertThatThrownBy(() -> solo.tick(1)).isInstanceOf(IllegalStateException.class);

        assertThat(world.entityCount()).isOne();
        assertThat(world.has(entity, Crate.class)).isFalse();
    }

    @Test
    void aThrowingOwnTickDiscardsItsBufferResetsTheTickAndRethrows() {
        var solo = engine.system(Operator.class, "solo");
        operator.action(commands -> {
            commands.create();
            throw new IllegalStateException("boom");
        });

        assertThatThrownBy(() -> solo.tick(1)).hasMessage("boom");
        assertThat(world.entityCount()).isZero();

        // Not in a tick any more: structural calls work, and the next tick runs normally.
        world.create();
        operator.action(commands -> commands.create());
        solo.tick(1);

        assertThat(world.entityCount()).isEqualTo(2);
        assertThat(log.entries()).containsExactly("Operator.solo", "Operator.solo");
    }

    // The defined order under activation.

    @Test
    void activationNeverChangesTheDefinedOrder() {
        var shuffled = engine.systems(Shuffled.class);
        shuffled.tick(1);
        var order = log.entries();

        assertThat(order)
                .containsExactly(
                        "ShuffleA.a2", "ShuffleB.b1", "ShuffleB.b2", "ShuffleC.c1", "ShuffleA.a1", "ShuffleC.c2");

        var handles = List.of(
                engine.system(ShuffleA.class, "a1"),
                engine.system(ShuffleA.class, "a2"),
                engine.system(ShuffleB.class, "b1"),
                engine.system(ShuffleB.class, "b2"),
                engine.system(ShuffleC.class, "c1"),
                engine.system(ShuffleC.class, "c2"));
        var random = new Random(20261207L);
        for (var tick = 0; tick < 200; tick++) {
            var expected = new ArrayList<String>();
            for (var handle : handles) {
                handle.activate();
                if (random.nextBoolean()) {
                    handle.deactivate();
                }
            }
            for (var entry : order) {
                if (handles.get(indexOf(entry)).isActive()) {
                    expected.add(entry);
                }
            }
            log.clear();

            shuffled.tick(1);

            assertThat(log.entries()).as("tick %d", tick).isEqualTo(expected);
        }
    }

    // The handle of a system, as `Host.method`, in the order of the handles above.
    private static int indexOf(String entry) {
        return List.of("ShuffleA.a1", "ShuffleA.a2", "ShuffleB.b1", "ShuffleB.b2", "ShuffleC.c1", "ShuffleC.c2")
                .indexOf(entry);
    }

    /// A subclass bound in place of its host.
    static final class BrightBeacon extends Beacon {

        BrightBeacon(Log log) {
            super(log);
        }
    }
}
