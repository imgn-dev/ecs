package be.imgn.ecs.tests;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.ChildOf;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.snapshots.components.Anchor;
import be.imgn.ecs.tests.snapshots.components.Blend;
import be.imgn.ecs.tests.snapshots.components.Cooldown;
import be.imgn.ecs.tests.snapshots.components.Foe;
import be.imgn.ecs.tests.snapshots.components.Gauge;
import be.imgn.ecs.tests.snapshots.components.Hue;
import be.imgn.ecs.tests.snapshots.components.Marked;
import be.imgn.ecs.tests.snapshots.components.Mood;
import be.imgn.ecs.tests.snapshots.components.PhysicsHandle;
import be.imgn.ecs.tests.snapshots.components.Sealed;
import be.imgn.ecs.tests.snapshots.components.Shadow;
import be.imgn.ecs.tests.snapshots.components.SpriteTexture;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/// What the snapshot tests share: writing and reading snapshots, component values, and descriptions of entities
/// that compare worlds.
final class SnapshotValues {

    private SnapshotValues() {}

    /// Writes a snapshot of a world.
    static byte[] snapshot(World world) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            world.writeSnapshot(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /// Reads a snapshot into a world.
    static void load(World world, byte[] bytes) throws IOException {
        world.readSnapshot(new DataInputStream(new ByteArrayInputStream(bytes)));
    }

    /// Reads a snapshot into a world, expecting no failure.
    static void loaded(World world, byte[] bytes) {
        try {
            load(world, bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /// Reads a component of an entity.
    static <C> C read(World world, Class<C> component, long entity) {
        var value = world.newValue(component);
        world.store(component).read(entity, value);
        return value;
    }

    /// A gauge with every field set from a seed, and a friend.
    static Gauge gauge(int seed, long friend) {
        var gauge = new Gauge();
        gauge.flag = seed % 2 == 0;
        gauge.tiny = (byte) -seed;
        gauge.small = (short) (seed * 300);
        gauge.letter = (char) ('a' + seed);
        gauge.count = seed;
        gauge.big = seed * 10_000_000_000L;
        gauge.ratio = seed / 4f;
        gauge.precise = seed / 3d;
        gauge.label = seed % 3 == 0 ? null : "gauge é😀 " + seed;
        gauge.mood = List.of(Mood.CALM, Mood.ANGRY, Mood.SLEEPY).get(seed % 3);
        gauge.friend = friend;
        gauge.scratch = 100 + seed;
        return gauge;
    }

    /// A hue from a world, with its channels set.
    static Hue hue(World world, float red, @Nullable Mood mood, @Nullable String name, long owner) {
        var hue = world.newValue(Hue.class);
        hue.red(red);
        hue.mood(mood);
        hue.name(name);
        hue.owner(owner);
        return hue;
    }

    /// A blend from a world.
    static Blend blend(World world, int weight, double alpha) {
        var blend = world.newValue(Blend.class);
        blend.weight = weight;
        blend.alpha(alpha);
        return blend;
    }

    /// A cooldown.
    static Cooldown cooldown(int left, int cached) {
        var cooldown = new Cooldown();
        cooldown.left = left;
        cooldown.cached = cached;
        return cooldown;
    }

    /// An anchor.
    static Anchor anchor(long target) {
        var anchor = new Anchor();
        anchor.target = target;
        return anchor;
    }

    /// A child-of relationship.
    static ChildOf childOf(long parent) {
        var childOf = new ChildOf();
        childOf.parent = parent;
        return childOf;
    }

    /// Describes an entity: whether it is alive, then each component it has with its serialized values, entity
    /// references included as stored; `transient` fields are left out.
    static String describe(World world, long entity) {
        if (!world.isAlive(entity)) {
            return "dead";
        }
        var parts = new ArrayList<String>();
        if (world.has(entity, Gauge.class)) {
            var g = read(world, Gauge.class, entity);
            parts.add("Gauge(" + g.flag + "," + g.tiny + "," + g.small + "," + g.letter + "," + g.count + "," + g.big
                    + "," + g.ratio + "," + g.precise + "," + g.label + "," + g.mood + "," + g.friend + ")");
        }
        if (world.has(entity, Hue.class)) {
            var h = read(world, Hue.class, entity);
            parts.add("Hue(" + h.red() + "," + h.mood() + "," + h.name() + "," + h.owner() + ")");
        }
        if (world.has(entity, Blend.class)) {
            var b = read(world, Blend.class, entity);
            parts.add("Blend(" + b.weight + "," + b.alpha() + ")");
        }
        if (world.has(entity, Cooldown.class)) {
            var c = read(world, Cooldown.class, entity);
            parts.add("Cooldown(" + c.left + ")");
        }
        others(world, entity, parts);
        return String.join(" ", parts);
    }

    // The relationships, the components left out of snapshots and the tags of an entity.
    private static void others(World world, long entity, List<String> parts) {
        if (world.has(entity, Anchor.class)) {
            parts.add("Anchor(" + read(world, Anchor.class, entity).target + ")");
        }
        if (world.has(entity, ChildOf.class)) {
            parts.add("ChildOf(" + read(world, ChildOf.class, entity).parent + ")");
        }
        if (world.has(entity, SpriteTexture.class)) {
            var s = read(world, SpriteTexture.class, entity);
            parts.add("SpriteTexture(" + s.atlasKey + "," + s.texture + ")");
        }
        if (world.has(entity, PhysicsHandle.class)) {
            parts.add("PhysicsHandle");
        }
        if (world.has(entity, Shadow.class)) {
            parts.add("Shadow(" + read(world, Shadow.class, entity).target + ")");
        }
        for (var tag : List.of(Marked.class, Sealed.class, Foe.class)) {
            if (world.has(entity, tag)) {
                parts.add(tag.getSimpleName());
            }
        }
    }

    /// Describes entities, by handle, in order.
    static Map<Long, String> describeAll(World world, List<Long> entities) {
        var described = new LinkedHashMap<Long, String>();
        for (var entity : entities) {
            described.put(entity, describe(world, entity));
        }
        return described;
    }

    /// Returns every live entity holding a gauge, by its gauge's count.
    static Map<Integer, Long> byCount(World world) {
        var found = new LinkedHashMap<Integer, Long>();
        var gauge = world.newValue(Gauge.class);
        try (var cursor = world.query(Aspect.with(Gauge.class)).cursor()) {
            while (cursor.next()) {
                world.store(Gauge.class).read(cursor, gauge);
                found.put(gauge.count, cursor.entity());
            }
        }
        return found;
    }

    /// Returns the entity of a count found by [#byCount(World)].
    static long entityOf(Map<Integer, Long> entities, int count) {
        var entity = entities.get(count);
        if (entity == null) {
            throw new AssertionError("No entity holds a gauge of count " + count);
        }
        return entity;
    }

    /// Returns the sources of a relationship's target, in walk order.
    static List<Long> sources(World world, Class<?> relationship, long target) {
        var store = world.relationStore(relationship);
        var sources = new ArrayList<Long>();
        for (var source = store.firstSource(target); source != 0L; source = store.nextSource(source)) {
            sources.add(source);
        }
        return sources;
    }
}
