package be.imgn.ecs.tests;

import static be.imgn.ecs.tests.SnapshotValues.anchor;
import static be.imgn.ecs.tests.SnapshotValues.blend;
import static be.imgn.ecs.tests.SnapshotValues.byCount;
import static be.imgn.ecs.tests.SnapshotValues.childOf;
import static be.imgn.ecs.tests.SnapshotValues.cooldown;
import static be.imgn.ecs.tests.SnapshotValues.describe;
import static be.imgn.ecs.tests.SnapshotValues.describeAll;
import static be.imgn.ecs.tests.SnapshotValues.entityOf;
import static be.imgn.ecs.tests.SnapshotValues.gauge;
import static be.imgn.ecs.tests.SnapshotValues.hue;
import static be.imgn.ecs.tests.SnapshotValues.loaded;
import static be.imgn.ecs.tests.SnapshotValues.read;
import static be.imgn.ecs.tests.SnapshotValues.snapshot;
import static be.imgn.ecs.tests.SnapshotValues.sources;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.snapshots.Archive;
import be.imgn.ecs.tests.snapshots.Archivists;
import be.imgn.ecs.tests.snapshots.Forecast;
import be.imgn.ecs.tests.snapshots.Forecasting;
import be.imgn.ecs.tests.snapshots.Snapshotting;
import be.imgn.ecs.tests.snapshots.components.Anchor;
import be.imgn.ecs.tests.snapshots.components.Cooldown;
import be.imgn.ecs.tests.snapshots.components.Gauge;
import be.imgn.ecs.tests.snapshots.components.Hue;
import be.imgn.ecs.tests.snapshots.components.Marked;
import be.imgn.ecs.tests.snapshots.components.Mood;
import be.imgn.ecs.tests.snapshots.components.PhysicsHandle;
import be.imgn.ecs.tests.snapshots.components.RigidBody;
import be.imgn.ecs.tests.snapshots.components.Sealed;
import be.imgn.ecs.tests.snapshots.components.Shadow;
import be.imgn.ecs.tests.snapshots.components.SpriteTexture;
import be.imgn.ecs.tests.snapshots.components.Texture;
import be.imgn.inject.Injector;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Snapshots through generated components, between worlds of separate injectors: into an empty world (same
/// handles), into a world emptied by destroying its entities, and into a non-empty world (new handles, references
/// remapped); components and fields left out of snapshots, a provided value, and relationships.
class SnapshotRoundTripTest {

    private final List<Injector> injectors = new ArrayList<>();

    @AfterEach
    void close() {
        injectors.forEach(Injector::close);
    }

    @Test
    void aRoundTripIntoAnEmptyWorldRestoresHandlesValuesAndTablesAndTheHandlesOfLaterCreates() {
        var source = world();
        var entities = populate(source);
        var bytes = snapshot(source);
        var target = world();
        assertThat(target.entityCount()).isZero();

        loaded(target, bytes);

        assertThat(describeAll(target, entities)).isEqualTo(describeAll(source, entities));
        assertThat(target.entityCount()).isEqualTo(source.entityCount());
        long both = entities.get(6);
        assertThat(read(source, Gauge.class, both).scratch).isEqualTo(102);
        assertThat(read(target, Gauge.class, both).scratch).isEqualTo(3);
        assertThat(read(target, Cooldown.class, both).cached).isEqualTo(3);
        assertThat(List.of(target.create(), target.create(), target.create()))
                .isEqualTo(List.of(source.create(), source.create(), source.create()));
    }

    @Test
    void aWorldEmptiedByDestroyingItsEntitiesReusesTheirRowsWithTransientFieldsAtTheirDefaults() {
        var source = world();
        var kept = new ArrayList<Long>();
        for (var i = 0; i < 4; i++) {
            var entity = source.create();
            source.add(entity, cooldown(i, 50 + i));
            source.add(entity, gauge(i + 1, 0L));
            kept.add(entity);
        }
        var bytes = snapshot(source);
        var target = world();
        for (var i = 0; i < 6; i++) {
            var entity = target.create();
            target.add(entity, cooldown(90, 77));
            target.add(entity, gauge(40 + i, 0L));
        }
        for (var entity : byCount(target).values()) {
            target.destroy(entity);
        }
        assertThat(target.entityCount()).isZero();

        loaded(target, bytes);

        for (var i = 0; i < 4; i++) {
            long entity = kept.get(i);
            assertThat(read(target, Cooldown.class, entity).left).isEqualTo(i);
            assertThat(read(target, Cooldown.class, entity).cached).isEqualTo(3);
            assertThat(read(target, Gauge.class, entity).count).isEqualTo(i + 1);
            assertThat(read(target, Gauge.class, entity).scratch).isEqualTo(3);
        }
    }

    @Test
    void aRoundTripIntoANonEmptyWorldGivesNewHandlesRemapsReferencesAndLeavesResidentsAsTheyWere() {
        var source = world();
        var friend = source.create();
        source.add(friend, gauge(2, 0L));
        var holder = source.create();
        var gone = source.create();
        source.add(holder, gauge(1, friend));
        source.add(holder, hue(source, 0.5f, Mood.ANGRY, "held", friend));
        var stale = source.create();
        source.add(stale, gauge(3, gone));
        source.add(stale, hue(source, 0.25f, null, null, gone));
        source.destroy(gone);
        var bytes = snapshot(source);
        var target = world();
        var resident = target.create();
        target.add(resident, gauge(9, 0L));
        target.add(resident, Marked.class);
        var residentBefore = describe(target, resident);
        var residents = target.entityCount();

        loaded(target, bytes);

        var loaded = byCount(target);
        assertThat(loaded).containsOnlyKeys(1, 2, 3, 9);
        assertThat(entityOf(loaded, 9)).isEqualTo(resident);
        assertThat(describe(target, resident)).isEqualTo(residentBefore);
        assertThat(target.entityCount()).isEqualTo(residents + 3);
        long newHolder = entityOf(loaded, 1);
        long newFriend = entityOf(loaded, 2);
        long newStale = entityOf(loaded, 3);
        // The friend was saved under the handle the resident holds here, so it needs a new one.
        assertThat(friend).isEqualTo(resident);
        assertThat(List.of(newHolder, newFriend, newStale))
                .doesNotHaveDuplicates()
                .doesNotContain(resident);
        assertThat(read(target, Gauge.class, newHolder).friend).isEqualTo(newFriend);
        assertThat(read(target, Hue.class, newHolder).owner()).isEqualTo(newFriend);
        assertThat(read(target, Gauge.class, newStale).friend).isZero();
        assertThat(read(target, Hue.class, newStale).owner()).isZero();
        assertThat(read(target, Hue.class, newHolder).name()).isEqualTo("held");
        assertThat(read(target, Gauge.class, newFriend).friend).isZero();
    }

    @Test
    void componentsAndFieldsLeftOutOfSnapshotsAndProvidedValuesAreNotLoadedAndTexturesAreResolvedAgain() {
        var sourceInjector = injector();
        var sourceEngine = sourceInjector.getInstance(Engine.class);
        var source = sourceEngine.world();
        sourceEngine.systems(Forecasting.class).tick(1);
        var other = source.create();
        var sprite = source.create();
        var spriteTexture = new SpriteTexture();
        spriteTexture.atlasKey = "hero";
        spriteTexture.texture = new Texture("stale");
        var physics = new PhysicsHandle();
        physics.body = new RigidBody();
        var shadow = new Shadow();
        shadow.target = other;
        source.add(sprite, spriteTexture);
        source.add(sprite, physics);
        source.add(sprite, shadow);
        source.add(sprite, gauge(4, 0L));
        var bytes = snapshot(source);
        assertThat(new String(bytes, StandardCharsets.ISO_8859_1)).doesNotContain("fog");
        assertThat(new String(bytes, StandardCharsets.UTF_16BE)).doesNotContain("fog");
        var targetInjector = injector();
        var targetEngine = targetInjector.getInstance(Engine.class);
        var target = targetEngine.world();
        targetEngine.systems(Forecasting.class).tick(1);

        loaded(target, bytes);

        assertThat(target.has(sprite, PhysicsHandle.class)).isFalse();
        assertThat(target.has(sprite, Shadow.class)).isFalse();
        assertThat(read(target, Gauge.class, sprite).scratch).isEqualTo(3);
        assertThat(read(target, SpriteTexture.class, sprite).atlasKey).isEqualTo("hero");
        assertThat(read(target, SpriteTexture.class, sprite).texture).isNull();
        targetEngine.systems(Snapshotting.class).tick(1);
        assertThat(read(target, SpriteTexture.class, sprite).texture).isEqualTo(new Texture("hero"));
        var archive = targetInjector.getInstance(Archive.class);
        archive.clear();
        targetEngine.system(Archivists.class, "forecast").tick(1);
        assertThat(archive.entries()).containsExactly("weather " + Forecast.WEATHER);
    }

    @Test
    void childOfHierarchiesReloadWithTheirWalksAndAStaleNoneRelationshipLoadsUnlinked() {
        var source = world();
        var root = labelled(source, 10);
        var a = labelled(source, 11);
        var b = labelled(source, 12);
        var c = labelled(source, 13);
        var d = labelled(source, 14);
        var e = labelled(source, 15);
        source.add(a, childOf(root));
        source.add(b, childOf(root));
        source.add(c, childOf(a));
        // d sits in another table; destroying b swap-moves a row; e moves from a to root, so to its head.
        source.add(d, childOf(root));
        source.add(d, anchor(root));
        source.add(e, childOf(a));
        source.destroy(b);
        source.add(e, childOf(root));
        assertThat(labelsOf(source, sources(source, ChildOf.class, root))).containsExactly(15, 14, 11);
        var gone = labelled(source, 20);
        var anchored = labelled(source, 21);
        source.add(anchored, anchor(gone));
        source.destroy(gone);
        var bytes = snapshot(source);

        var empty = world();
        loaded(empty, bytes);
        assertThat(sources(empty, ChildOf.class, root)).isEqualTo(sources(source, ChildOf.class, root));
        assertThat(sources(empty, ChildOf.class, a)).isEqualTo(sources(source, ChildOf.class, a));
        assertThat(read(empty, Anchor.class, anchored).target).isEqualTo(gone);
        assertThatThrownBy(() -> empty.relationStore(Anchor.class).nextSource(anchored))
                .isInstanceOf(IllegalArgumentException.class);

        var busy = world();
        labelled(busy, 99);
        loaded(busy, bytes);
        var labels = byCount(busy);
        // The walks of the loaded hierarchy are those of the saved one, entity for entity.
        assertThat(labelsOf(busy, sources(busy, ChildOf.class, entityOf(labels, 10))))
                .isEqualTo(labelsOf(source, sources(source, ChildOf.class, root)))
                .containsExactly(15, 14, 11);
        assertThat(labelsOf(busy, sources(busy, ChildOf.class, entityOf(labels, 11))))
                .containsExactly(13);
        long loadedAnchored = entityOf(labels, 21);
        assertThat(read(busy, Anchor.class, loadedAnchored).target).isZero();
        assertThatThrownBy(() -> busy.relationStore(Anchor.class).nextSource(loadedAnchored))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // Creates entities of every column kind, each shape, tags, several tables, an entity with no component, a
    // relationship and churned indices; removes the tag the gauge observer adds, so the snapshot holds only these.
    private static List<Long> populate(World world) {
        var churned = new ArrayList<Long>();
        for (var i = 0; i < 4; i++) {
            churned.add(world.create());
        }
        world.destroy(churned.get(1));
        world.destroy(churned.get(3));
        var recycled = world.create();
        var bare = world.create();
        var both = world.create();
        world.add(recycled, gauge(1, bare));
        world.add(recycled, Marked.class);
        world.add(both, gauge(2, recycled));
        world.add(both, hue(world, 0.75f, Mood.SLEEPY, "both 🌈", recycled));
        world.add(both, blend(world, 7, 0.125));
        world.add(both, cooldown(4, 44));
        var accessor = world.create();
        world.add(accessor, hue(world, -1.5f, null, null, 0L));
        world.add(accessor, blend(world, -3, Double.MIN_VALUE));
        world.add(churned.get(0), Marked.class);
        world.add(churned.get(2), anchor(both));
        var entities = new ArrayList<>(churned);
        entities.addAll(List.of(recycled, bare, both, accessor));
        return entities;
    }

    private static long labelled(World world, int label) {
        var entity = world.create();
        world.add(entity, gauge(label, 0L));
        world.remove(entity, Sealed.class);
        return entity;
    }

    private static List<Integer> labelsOf(World world, List<Long> entities) {
        var found = new ArrayList<Integer>();
        for (var entity : entities) {
            found.add(read(world, Gauge.class, entity).count);
        }
        return found;
    }

    private World world() {
        return injector().getInstance(Engine.class).world();
    }

    private Injector injector() {
        var injector = Injectors.create();
        injectors.add(injector);
        return injector;
    }
}
