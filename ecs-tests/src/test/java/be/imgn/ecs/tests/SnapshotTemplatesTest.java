package be.imgn.ecs.tests;

import static be.imgn.ecs.tests.SnapshotValues.blend;
import static be.imgn.ecs.tests.SnapshotValues.childOf;
import static be.imgn.ecs.tests.SnapshotValues.describe;
import static be.imgn.ecs.tests.SnapshotValues.gauge;
import static be.imgn.ecs.tests.SnapshotValues.hue;
import static be.imgn.ecs.tests.SnapshotValues.read;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.Template;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.snapshots.components.Foe;
import be.imgn.ecs.tests.snapshots.components.Gauge;
import be.imgn.ecs.tests.snapshots.components.Marked;
import be.imgn.ecs.tests.snapshots.components.Mood;
import be.imgn.inject.Injector;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Templates written and read: a derived template with tags spawns what the original spawns, in its world and in
/// another; another world's template is refused; a relationship whose target is not alive in the reading world is
/// refused, while a dead plain entity reference loads.
class SnapshotTemplatesTest {

    private final List<Injector> injectors = new ArrayList<>();

    @AfterEach
    void close() {
        injectors.forEach(Injector::close);
    }

    @Test
    void aDerivedTemplateWithTagsReadBackSpawnsWhatTheOriginalSpawns() throws IOException {
        var world = world();
        var base = world.template().with(gauge(6, 0L)).tag(Marked.class).build();
        var derived = base.derive()
                .with(hue(world, 0.25f, Mood.ANGRY, "derived", 0L))
                .with(blend(world, 3, 0.75))
                .tag(Foe.class)
                .build();
        var bytes = write(world, derived);

        var loaded = templateOf(world, bytes);
        var elsewhere = world();
        var loadedElsewhere = templateOf(elsewhere, bytes);

        var original = describe(world, world.spawn(derived));
        assertThat(original).contains("Gauge(", "Hue(0.25,ANGRY,derived,0)", "Blend(3,0.75)", "Marked", "Foe");
        assertThat(describe(world, world.spawn(loaded))).isEqualTo(original);
        assertThat(describe(elsewhere, elsewhere.spawn(loadedElsewhere))).isEqualTo(original);
    }

    @Test
    void anotherWorldsTemplateIsNotWritten() {
        var template = world().template().with(gauge(1, 0L)).build();

        assertThatThrownBy(() -> write(world(), template)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aRelationshipWhoseTargetIsNotAliveInTheReadingWorldIsRefusedWhileADeadPlainReferenceLoads()
            throws IOException {
        var world = world();
        var parent = world.create();
        var gone = world.create();
        var child = world.template().with(childOf(parent)).with(gauge(2, gone)).build();
        var plain = write(world, world.template().with(gauge(3, gone)).build());
        world.destroy(gone);
        var bytes = write(world, child);
        world.destroy(parent);
        var entities = world.entityCount();

        assertThatThrownBy(() -> templateOf(world, bytes)).isInstanceOf(IllegalArgumentException.class);
        assertThat(world.entityCount()).isEqualTo(entities);
        var elsewhere = world();
        assertThatThrownBy(() -> templateOf(elsewhere, bytes)).isInstanceOf(IllegalArgumentException.class);
        var spawned = world.spawn(templateOf(world, plain));
        assertThat(read(world, Gauge.class, spawned).friend).isEqualTo(gone);
    }

    private static byte[] write(World world, Template template) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            world.writeTemplate(template, out);
        }
        return bytes.toByteArray();
    }

    private static Template templateOf(World world, byte[] bytes) throws IOException {
        return world.readTemplate(new DataInputStream(new ByteArrayInputStream(bytes)));
    }

    private World world() {
        var injector = Injectors.create();
        injectors.add(injector);
        return injector.getInstance(Engine.class).world();
    }
}
