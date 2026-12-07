package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.parallel.Fanout;
import be.imgn.ecs.tests.parallel.Faulting;
import be.imgn.ecs.tests.parallel.Switchboard;
import be.imgn.ecs.tests.parallel.components.Fuse;
import be.imgn.ecs.tests.parallel.components.Ghost;
import be.imgn.ecs.tests.parallel.components.Grain;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// The lifecycle of an engine with workers (Milestone 11): closing joins every worker, twice is a no-op, closing or
/// ticking from inside a tick or an observer throws, and a closed engine refuses ticks and toggles at record time,
/// after the delta check, while a toggle recorded before the close still applies at the last cursor close.
class ParallelLifecycleTest {

    private static final String CLOSED = "The engine is closed";
    private static final String CLOSED_TOGGLES =
            "The engine is closed: its systems are no longer activated or deactivated";

    private final RecordingFactory factory = new RecordingFactory();
    private final Injector injector = Injector.builder()
            .bind(EngineConfig.class, EngineConfig.defaults().workers(factory, 3))
            .build();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void closingTheEngineJoinsEveryWorkerAndTwiceIsANoOp() {
        engine.systems(Fanout.class).tick(1f);
        assertThat(factory.threads()).hasSize(3).allMatch(Thread::isAlive);
        engine.close();
        engine.close();
        assertThat(factory.threads()).noneMatch(Thread::isAlive);
    }

    @Test
    void closingTheInjectorJoinsEveryWorker() {
        var own = new RecordingFactory();
        var other = Injector.builder()
                .bind(EngineConfig.class, EngineConfig.defaults().workers(own, 3))
                .build();
        other.getInstance(Engine.class).systems(Fanout.class).tick(1f);
        other.close();
        assertThat(own.threads()).hasSize(3).noneMatch(Thread::isAlive);
    }

    @Test
    void closingOrTickingFromInsideATickThrows() {
        var switchboard = injector.getInstance(Switchboard.class);
        var fanout = engine.systems(Fanout.class);
        switchboard.hook(engine::close);
        assertThatThrownBy(() -> fanout.tick(1f)).isInstanceOf(IllegalStateException.class);
        switchboard.hook(() -> fanout.tick(1f));
        assertThatThrownBy(() -> fanout.tick(1f)).isInstanceOf(IllegalStateException.class);
        switchboard.hook(null);
        fanout.tick(1f);
        assertThat(factory.threads()).allMatch(Thread::isAlive);
    }

    @Test
    void closingOrTickingFromInsideAnObserverThrows() {
        var faulting = injector.getInstance(Faulting.class);
        var fanout = engine.systems(Fanout.class);
        faulting.create(null, engine::close);
        assertThatThrownBy(() -> world.add(world.create(), Fuse.class)).isInstanceOf(IllegalStateException.class);
        faulting.create(null, () -> fanout.tick(1f));
        assertThatThrownBy(() -> world.add(world.create(), Fuse.class)).isInstanceOf(IllegalStateException.class);
        faulting.create(null, null);
        fanout.tick(1f);
        assertThat(factory.threads()).allMatch(Thread::isAlive);
    }

    @Test
    void aClosedEngineRefusesTicksAndTogglesAtRecordTime() {
        var fanout = engine.systems(Fanout.class);
        var victim = engine.system(Switchboard.class, "victim");
        var host = fanout.host(Switchboard.class);
        fanout.tick(1f);
        engine.close();

        assertThatThrownBy(() -> fanout.tick(1f)).hasMessage(CLOSED);
        assertThatThrownBy(() -> victim.tick(1f)).hasMessage(CLOSED);
        assertThatThrownBy(victim::activate).hasMessage(CLOSED_TOGGLES);
        assertThatThrownBy(victim::deactivate).hasMessage(CLOSED_TOGGLES);
        assertThatThrownBy(host::activate).hasMessage(CLOSED_TOGGLES);
        assertThatThrownBy(host::deactivate).hasMessage(CLOSED_TOGGLES);

        var entity = world.create();
        world.add(entity, world.newValue(Grain.class));
        try (var cursor = world.query(Aspect.with(Grain.class)).cursor()) {
            assertThat(cursor.next()).isTrue();
            assertThatThrownBy(() -> world.commands().activate(victim)).hasMessage(CLOSED_TOGGLES);
            assertThatThrownBy(() -> world.commands().deactivate(host)).hasMessage(CLOSED_TOGGLES);
        }

        // An observer fired by a World call after the close still dispatches; its buffer refuses toggles.
        var switchboard = injector.getInstance(Switchboard.class);
        switchboard.haunt(commands -> commands.activate(victim));
        assertThatThrownBy(() -> world.add(world.create(), Ghost.class)).hasMessage(CLOSED_TOGGLES);
    }

    @Test
    void aToggleRecordedBeforeACloseMadeWithItsCursorOpenAppliesAtTheLastCursorClose() {
        var victim = engine.system(Switchboard.class, "victim");
        var entity = world.create();
        world.add(entity, world.newValue(Grain.class));
        var cursor = world.query(Aspect.with(Grain.class)).cursor();
        assertThat(cursor.next()).isTrue();
        world.commands().deactivate(victim);
        engine.close();
        assertThat(victim.isActive()).isTrue();
        cursor.close();
        assertThat(victim.isActive()).isFalse();
        assertThat(factory.threads()).hasSize(3).noneMatch(Thread::isAlive);
    }

    @Test
    void afterTheCloseABadDeltaStillThrowsFirstAndAGoodOneThrowsClosedEvenWithACursorOpen() {
        var fanout = engine.systems(Fanout.class);
        var victim = engine.system(Switchboard.class, "victim");
        engine.close();
        assertThatThrownBy(() -> fanout.tick(-1f)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> victim.tick(Float.NaN)).isInstanceOf(IllegalArgumentException.class);
        var entity = world.create();
        world.add(entity, world.newValue(Grain.class));
        try (var cursor = world.query(Aspect.with(Grain.class)).cursor()) {
            assertThat(cursor.next()).isTrue();
            assertThatThrownBy(() -> fanout.tick(1f)).hasMessage(CLOSED);
            assertThatThrownBy(() -> victim.tick(1f)).hasMessage(CLOSED);
        }
    }
}
