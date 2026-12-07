package be.imgn.ecs.tests;

import static be.imgn.ecs.tests.SnapshotValues.byCount;
import static be.imgn.ecs.tests.SnapshotValues.describeAll;
import static be.imgn.ecs.tests.SnapshotValues.entityOf;
import static be.imgn.ecs.tests.SnapshotValues.gauge;
import static be.imgn.ecs.tests.SnapshotValues.hue;
import static be.imgn.ecs.tests.SnapshotValues.load;
import static be.imgn.ecs.tests.SnapshotValues.loaded;
import static be.imgn.ecs.tests.SnapshotValues.snapshot;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.Template;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.snapshots.Archive;
import be.imgn.ecs.tests.snapshots.Snapshotting;
import be.imgn.ecs.tests.snapshots.components.Cue;
import be.imgn.ecs.tests.snapshots.components.Marked;
import be.imgn.ecs.tests.snapshots.components.Mood;
import be.imgn.ecs.tests.snapshots.components.Sealed;
import be.imgn.inject.Injector;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// What a load does beside its rows: change-filtered systems and observers see the loaded entities, observers'
/// commands apply before the load returns, a failing observer or a failing load, and the states in which snapshots
/// may be read and written.
class SnapshotEventsTest {

    private final List<Injector> injectors = new ArrayList<>();

    @AfterEach
    void close() {
        injectors.forEach(Injector::close);
    }

    @Test
    void changeFilteredSystemsSeeEveryLoadedRowOnTheirNextRunAndNothingAfter() {
        var bytes = saved();
        var injector = injector();
        var engine = injector.getInstance(Engine.class);
        var snapshotting = engine.systems(Snapshotting.class);
        snapshotting.tick(1);
        var archive = injector.getInstance(Archive.class);
        loaded(engine.world(), bytes);
        archive.clear();

        snapshotting.tick(1);
        var first = archive.entries();
        archive.clear();
        snapshotting.tick(1);

        var loaded = byCount(engine.world());
        assertThat(first)
                .containsExactlyInAnyOrder(
                        "changed " + entityOf(loaded, 1) + " 1",
                        "changed " + entityOf(loaded, 2) + " 2",
                        "added Hue " + entityOf(loaded, 2));
        assertThat(archive.entries()).isEmpty();
    }

    @Test
    void creationAndAdditionObserversRunOncePerLoadedEntityAndTheirCommandsApplyBeforeTheLoadReturns() {
        var bytes = saved();
        var injector = injector();
        var world = injector.getInstance(Engine.class).world();
        var archive = injector.getInstance(Archive.class);

        loaded(world, bytes);

        var loaded = byCount(world);
        long one = entityOf(loaded, 1);
        long two = entityOf(loaded, 2);
        assertThat(archive.entries())
                .containsExactlyInAnyOrder(
                        "create " + one + " 1",
                        "create " + two + " 2",
                        "add Gauge " + one + " 1",
                        "add Gauge " + two + " 2",
                        "add Hue " + two + " 0.5");
        assertThat(world.has(one, Sealed.class)).isTrue();
        assertThat(world.has(two, Sealed.class)).isTrue();
    }

    @Test
    void aLoadThroughAWorldObtainedBeforeTheEngineIsBuiltRunsNoObserver() {
        var bytes = saved();
        var injector = injector();
        var world = injector.getInstance(World.class);

        loaded(world, bytes);
        var engine = injector.getInstance(Engine.class);

        assertThat(engine.world()).isSameAs(world);
        assertThat(injector.getInstance(Archive.class).entries()).isEmpty();
        assertThat(byCount(world).values()).noneMatch(entity -> world.has(entity, Sealed.class));
    }

    @Test
    void anObserverThrowingDuringTheLoadsDispatchKeepsTheLoadedEntitiesAndTheNextLoadWorks() {
        var bytes = saved();
        var injector = injector();
        var world = injector.getInstance(Engine.class).world();
        var archive = injector.getInstance(Archive.class);
        archive.failing(true);

        assertThatThrownBy(() -> load(world, bytes))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("The gauge observer fails on ");
        assertThat(byCount(world)).containsOnlyKeys(1, 2);
        assertThat(world.entityCount()).isEqualTo(3);

        archive.failing(false);
        archive.clear();
        loaded(world, bytes);

        assertThat(world.entityCount()).isEqualTo(6);
        assertThat(archive.entries("add Gauge")).hasSize(2);
    }

    @Test
    void snapshotsAreNotReadOrWrittenDuringATickUnderACursorOrFromAnObserverWhileTemplatesAreWritten() {
        var bytes = saved();
        var injector = injector();
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        var template = world.template().with(gauge(5, 0L)).build();
        var templateBytes = templateBytes(world, template);
        var archive = injector.getInstance(Archive.class);
        var outcomes = new ArrayList<String>();
        archive.script(scripted -> outcomes.add(attempts(scripted, bytes, templateBytes, template)));

        engine.systems(Snapshotting.class).tick(1);
        var cued = world.create();
        world.add(cued, Cue.class);
        archive.script(null);
        try (var cursor = world.query(Aspect.with(Cue.class)).cursor()) {
            assertThat(cursor.next()).isTrue();
            outcomes.add(attempts(world, bytes, templateBytes, template));
        }

        assertThat(outcomes)
                .containsExactly(
                        "read: ISE, write: ISE, read template: ISE, write template: ok",
                        "read: ISE, write: ISE, read template: ISE, write template: ok",
                        "read: ISE, write: ISE, read template: ISE, write template: ok");
        assertThat(world.entityCount()).isEqualTo(1);
    }

    @Test
    void aFailedLoadLeavesTheWorldAsItWasAndRunsNoObserver() {
        var bytes = saved();
        // Cut inside the header, the catalogue, the entity records and the tables.
        for (var length : List.of(3, 12, 40, bytes.length / 3, bytes.length / 2, bytes.length - 9, bytes.length - 1)) {
            var truncated = Arrays.copyOf(bytes, length);
            var failing = residents();
            var untouched = residents();
            var before = describeAll(failing.world(), failing.residents());
            failing.archive().clear();

            assertThatThrownBy(() -> load(failing.world(), truncated)).isInstanceOf(IOException.class);

            assertThat(describeAll(failing.world(), failing.residents())).isEqualTo(before);
            assertThat(failing.world().entityCount())
                    .isEqualTo(untouched.world().entityCount());
            assertThat(failing.archive().entries()).isEmpty();
            assertThat(List.of(failing.world().create(), failing.world().create()))
                    .isEqualTo(List.of(
                            untouched.world().create(), untouched.world().create()));
            var empty = injector().getInstance(Engine.class).world();
            var fresh = injector().getInstance(Engine.class).world();
            assertThatThrownBy(() -> load(empty, truncated)).isInstanceOf(IOException.class);
            assertThat(empty.entityCount()).isZero();
            assertThat(empty.create()).isEqualTo(fresh.create());
        }
    }

    // A snapshot of two gauge entities, the second with a hue, and an entity with no component; the tag the gauge
    // observer adds is removed, so a load adds it again.
    private byte[] saved() {
        var world = injector().getInstance(Engine.class).world();
        var one = world.create();
        world.add(one, gauge(1, 0L));
        var two = world.create();
        world.add(two, gauge(2, one));
        world.add(two, hue(world, 0.5f, Mood.CALM, "two", one));
        world.add(world.create(), Marked.class);
        world.remove(one, Sealed.class);
        world.remove(two, Sealed.class);
        return snapshot(world);
    }

    // A world with resident entities, built the same way each time.
    private Residents residents() {
        var injector = injector();
        var world = injector.getInstance(Engine.class).world();
        var residents = new ArrayList<Long>();
        for (var i = 0; i < 3; i++) {
            var entity = world.create();
            world.add(entity, gauge(20 + i, 0L));
            residents.add(entity);
        }
        world.destroy(residents.remove(1));
        return new Residents(world, residents, injector.getInstance(Archive.class));
    }

    // Tries each snapshot call in the world's current state.
    private static String attempts(World world, byte[] bytes, byte[] templateBytes, Template template) {
        return "read: " + outcome(() -> load(world, bytes)) + ", write: "
                + outcome(() -> world.writeSnapshot(new DataOutputStream(new ByteArrayOutputStream())))
                + ", read template: "
                + outcome(() -> world.readTemplate(new DataInputStream(new ByteArrayInputStream(templateBytes))))
                + ", write template: "
                + outcome(() -> world.writeTemplate(template, new DataOutputStream(new ByteArrayOutputStream())));
    }

    private static String outcome(Call call) {
        try {
            call.run();
            return "ok";
        } catch (IllegalStateException e) {
            return "ISE";
        } catch (IOException e) {
            return "IOException";
        }
    }

    private static byte[] templateBytes(World world, Template template) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            world.writeTemplate(template, out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    private Injector injector() {
        var injector = Injectors.create();
        injectors.add(injector);
        return injector;
    }

    @FunctionalInterface
    private interface Call {
        void run() throws IOException;
    }

    private record Residents(World world, List<Long> residents, Archive archive) {}
}
