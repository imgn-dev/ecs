package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Previous;
import be.imgn.ecs.tests.components.Sprite;
import be.imgn.ecs.tests.values.Camera;
import be.imgn.ecs.tests.values.Cameras;
import be.imgn.ecs.tests.values.Dials;
import be.imgn.ecs.tests.values.FixedStep;
import be.imgn.ecs.tests.values.Frame;
import be.imgn.ecs.tests.values.Gauges;
import be.imgn.ecs.tests.values.Insist;
import be.imgn.ecs.tests.values.Measure;
import be.imgn.ecs.tests.values.Pacer;
import be.imgn.ecs.tests.values.Probe;
import be.imgn.ecs.tests.values.Probes;
import be.imgn.ecs.tests.values.Rarely;
import be.imgn.ecs.tests.values.Reading;
import be.imgn.ecs.tests.values.Scene;
import be.imgn.ecs.tests.values.Tempo;
import be.imgn.inject.Injector;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Provided values: every primitive kind and a reference flowing from providers to consumers in the same phase, a
/// later phase and another group; standalone, interval and deactivated providers; values not provided yet and `null`.
class ValuesTest {

    private static final String FORECAST_MISSING = "Value be.imgn.ecs.tests.values.Forecast has not been provided, or"
            + " its provider returned null: annotate the parameter @Nullable, or tick the provider first";

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Gauges gauges = injector.getInstance(Gauges.class);
    private final Dials dials = injector.getInstance(Dials.class);
    private final Probes probes = injector.getInstance(Probes.class);

    @AfterEach
    void close() {
        injector.close();
    }

    // An engine over the module's main classes alone, which declare no value annotation: the injector binds the
    // default empty set of value descriptors, and the engine builds and ticks.
    @Test
    void anEngineWithNoValueAnnotationBuildsAndTicks() throws Exception {
        var roots = Stream.of("be.imgn.ecs.Engine", "be.imgn.inject.Injector", "be.imgn.gaia.core.base.Preconditions")
                .map(ValuesTest::root)
                .toArray(URL[]::new);
        var thread = Thread.currentThread();
        var previous = thread.getContextClassLoader();
        try (var loader = new URLClassLoader(roots, ClassLoader.getPlatformClassLoader())) {
            thread.setContextClassLoader(loader);
            var injectorType = loader.loadClass("be.imgn.inject.Injector");
            var engineType = loader.loadClass("be.imgn.ecs.Engine");
            var isolated = injectorType.getMethod("create").invoke(null);
            var isolatedEngine =
                    injectorType.getMethod("getInstance", Class.class).invoke(isolated, engineType);
            var update = engineType
                    .getMethod("systems", Class.class)
                    .invoke(isolatedEngine, loader.loadClass("be.imgn.ecs.Update"));
            loader.loadClass("be.imgn.ecs.SystemGroup")
                    .getMethod("tick", float.class)
                    .invoke(update, 1f);
            injectorType.getMethod("close").invoke(isolated);

            assertThat(engineType.getClassLoader()).isSameAs(loader);
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    @Test
    void everyKindFlowsToConsumersInTheSamePhaseAndALaterPhase() {
        provide(true, 1, 2, 'c', 3, 4, 5.5);

        engine.systems(Measure.class).tick(1);

        assertOthers(dials.same(), true, 'c');
        assertNumbers(dials.same(), 1, 2, 3, 4, 5.5);
        assertOthers(dials.later(), true, 'c');
        assertNumbers(dials.later(), 1, 2, 3, 4, 5.5);
        assertThat(dials.same().weather()).isSameAs(Gauges.CLEAR);
        assertThat(dials.later().weather()).isSameAs(Gauges.CLEAR);
    }

    // Dials sorts before Gauges, so the tie-break alone would run its systems first, reading nothing yet.
    @Test
    void theProviderRunsBeforeItsConsumersEvenWhenTheTieBreakWouldPlaceItAfter() {
        provide(false, -1, -2, 'z', Integer.MAX_VALUE, Long.MIN_VALUE, -0.25);

        engine.systems(Measure.class).tick(1);

        assertThat(dials.same().numberRuns()).isOne();
        assertOthers(dials.same(), false, 'z');
        assertNumbers(dials.same(), -1, -2, Integer.MAX_VALUE, Long.MIN_VALUE, -0.25);
    }

    @Test
    void consumersInAnotherGroupReadTheLatestValue() {
        var measure = engine.systems(Measure.class);
        var probe = engine.systems(Probe.class);
        gauges.values().countAlone(3);
        measure.tick(1);
        gauges.values().countAlone(4);

        probe.tick(1);
        assertThat(probes.reading().count()).isEqualTo(3);

        measure.tick(1);
        probe.tick(1);
        assertThat(probes.reading().count()).isEqualTo(4);
        assertThat(probes.reading().weather()).isSameAs(Gauges.CLEAR);
    }

    @Test
    void aGroupedProviderTickedOnItsOwnUpdatesItsValue() {
        gauges.values().numbers((byte) 9, (short) 0, 7, 0, 0);

        engine.system(Gauges.class, "count").tick(0);
        engine.systems(Probe.class).tick(1);

        assertThat(probes.reading().count()).isEqualTo(7);
        assertThat(probes.reading().tiny()).isZero();
    }

    @Test
    void aStandaloneProviderTickedOnItsOwnUpdatesTheValueConsumedInAnotherGroup() {
        var scene = injector.getInstance(Scene.class);
        var seen = sprite(10, 10);
        var hidden = sprite(100, 10);
        var frame = engine.systems(Frame.class);
        frame.tick(1);
        assertThat(visible(seen)).isFalse();

        var camera = new Camera(0, 0, 50);
        scene.activeCamera(camera);
        frame.tick(1);
        assertThat(visible(seen)).as("the provider has not run again").isFalse();

        engine.system(Cameras.class, "selectCamera").tick(0);
        frame.tick(1);
        engine.systems(Probe.class).tick(1);

        assertThat(visible(seen)).isTrue();
        assertThat(visible(hidden)).isFalse();
        assertThat(probes.reading().camera()).isSameAs(camera);
    }

    // The vision's interpolation: the alpha is provided in the phase before the group's main phase.
    @Test
    void theRenderAlphaReachesItsConsumerInALaterPhase() {
        injector.getInstance(FixedStep.class).set(0.5f, 0.125f);
        var entity = sprite(8, 0);
        var previous = world.newValue(Previous.class);
        world.add(entity, previous);

        engine.systems(Frame.class).tick(1);

        var sprite = world.newValue(Sprite.class);
        world.store(Sprite.class).read(entity, sprite);
        assertThat(sprite.frame).isEqualTo(2);
    }

    @Test
    void anIntervalProviderStoresOnlyOnTheTicksItRuns() {
        var pacer = injector.getInstance(Pacer.class);
        var tempo = engine.systems(Tempo.class);
        var heard = new ArrayList<Integer>();

        for (var i = 0; i < 5; i++) {
            tempo.tick(0.25f);
            heard.add(pacer.heard());
        }

        assertThat(heard).containsExactly(0, 1, 1, 2, 2);
        assertThat(pacer.listened()).isEqualTo(5);
    }

    @Test
    void aDeactivatedProviderLeavesTheLastValueInPlace() {
        var measure = engine.systems(Measure.class);
        gauges.values().countAlone(1);
        measure.tick(1);
        engine.system(Gauges.class, "count").deactivate();
        gauges.values().numbers((byte) 0, (short) 0, 2, 2, 0);

        measure.tick(1);

        assertThat(dials.same().count()).isOne();
        assertThat(dials.same().big()).isEqualTo(2);
    }

    @Test
    void untilTheFirstProvisionPrimitivesReadZeroAndNullableReferencesNull() {
        engine.systems(Probe.class).tick(1);

        assertOthers(probes.reading(), false, '\0');
        assertNumbers(probes.reading(), 0, 0, 0, 0, 0);
        assertThat(probes.reading().alpha()).isZero();
        assertThat(probes.reading().weather()).isNull();
        assertThat(probes.reading().camera()).isNull();
        assertThat(probes.reading().numberRuns()).isOne();
        assertThat(probes.reading().otherRuns()).isOne();
    }

    // The tick's failure semantics apply: the exception ends the tick, and the next tick runs normally.
    @Test
    void untilTheFirstProvisionANonNullableReferenceConsumerThrowsNamingTheValue() {
        var insist = engine.systems(Insist.class);

        assertThatThrownBy(() -> insist.tick(1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(FORECAST_MISSING);

        engine.systems(Measure.class).tick(1);
        insist.tick(1);
        assertThat(probes.reading().weather()).isSameAs(Gauges.CLEAR);
    }

    @Test
    void anIntervalNonNullableReferenceConsumerDoesNotThrowOnTicksItDoesNotRun() {
        var rarely = engine.systems(Rarely.class);
        for (var i = 0; i < 3; i++) {
            rarely.tick(0.25f);
        }
        assertThat(probes.intervalRuns()).isZero();

        assertThatThrownBy(() -> rarely.tick(0.25f))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(FORECAST_MISSING);
    }

    @Test
    void aNullableProviderReturningNullReachesItsNullableConsumersAsNull() {
        var scene = injector.getInstance(Scene.class);
        var selectCamera = engine.system(Cameras.class, "selectCamera");
        var probe = engine.systems(Probe.class);
        var entity = sprite(0, 0);
        scene.activeCamera(new Camera(0, 0, 1));
        selectCamera.tick(0);
        probe.tick(1);
        assertThat(probes.reading().camera()).isNotNull();

        scene.activeCamera(null);
        selectCamera.tick(0);
        probe.tick(1);
        engine.systems(Frame.class).tick(1);

        assertThat(probes.reading().camera()).isNull();
        assertThat(visible(entity)).isFalse();
    }

    @Test
    // Breaks the provider's contract on purpose.
    @SuppressWarnings("NullAway")
    void aNonNullableProviderReturningNullMakesItsNonNullableConsumersThrow() {
        gauges.weather(null);

        assertThatThrownBy(() -> engine.systems(Measure.class).tick(1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(FORECAST_MISSING);

        engine.systems(Probe.class).tick(1);
        assertThat(probes.reading().weather()).isNull();
    }

    private void provide(boolean flag, int tiny, int small, char letter, int count, long big, double ratio) {
        gauges.values().numbers((byte) tiny, (short) small, count, big, ratio);
        gauges.values().others(flag, letter, Gauges.CLEAR);
    }

    private static void assertNumbers(Reading reading, int tiny, int small, int count, long big, double ratio) {
        assertThat(reading.tiny()).isEqualTo((byte) tiny);
        assertThat(reading.small()).isEqualTo((short) small);
        assertThat(reading.count()).isEqualTo(count);
        assertThat(reading.big()).isEqualTo(big);
        assertThat(reading.ratio()).isEqualTo(ratio);
    }

    private static void assertOthers(Reading reading, boolean flag, char letter) {
        assertThat(reading.flag()).isEqualTo(flag);
        assertThat(reading.letter()).isEqualTo(letter);
    }

    private long sprite(float x, float y) {
        var entity = world.create();
        var position = world.newValue(Position.class);
        position.x(x);
        position.y(y);
        world.add(entity, position);
        world.add(entity, world.newValue(Sprite.class));
        return entity;
    }

    private boolean visible(long entity) {
        var sprite = world.newValue(Sprite.class);
        world.store(Sprite.class).read(entity, sprite);
        return sprite.visible;
    }

    // The class-path root holding a class of the test's class path.
    private static URL root(String binaryName) {
        try {
            var type = Class.forName(binaryName, false, ValuesTest.class.getClassLoader());
            return type.getProtectionDomain().getCodeSource().getLocation();
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
