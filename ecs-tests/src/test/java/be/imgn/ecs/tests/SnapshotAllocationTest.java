package be.imgn.ecs.tests;

import static be.imgn.ecs.tests.SnapshotValues.gauge;
import static be.imgn.ecs.tests.SnapshotValues.hue;
import static be.imgn.ecs.tests.SnapshotValues.loaded;
import static be.imgn.ecs.tests.SnapshotValues.snapshot;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.snapshots.components.Foe;
import be.imgn.ecs.tests.snapshots.components.Mood;
import be.imgn.ecs.tests.snapshots.components.Pos;
import be.imgn.ecs.tests.snapshots.components.Vel;
import be.imgn.ecs.tests.snapshots.components.Vigor;
import com.sun.management.ThreadMXBean;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openjdk.jol.info.GraphLayout;

/// One load of a snapshot of a million entities into a trimmed world allocates at most 1.05 times the capacity it
/// creates, plus 64 KiB: the arrays it sizes once for the loaded rows, records and remapping, and little else. The
/// capacity is what the world holds after the load beyond what it held before, measured by walking it. A write
/// after the world's first allocates nothing, strings and enums included. It measures the loop thread, so it runs
/// without workers
/// only.
@Tag("loop-thread")
class SnapshotAllocationTest {

    private static final int ENTITIES = 1_000_000;

    static {
        // JOL reads record fields only through its own offset probe.
        System.setProperty("jol.magicFieldOffset", "true");
    }

    @Test
    void oneLoadIntoATrimmedWorldAllocatesLittleMoreThanTheCapacityItCreates() throws IOException {
        try (var source = Injectors.create();
                var warm = Injectors.create();
                var target = Injectors.create()) {
            var bytes = snapshot(populate(source.getInstance(Engine.class).world(), ENTITIES));
            var warmWorld = warm.getInstance(Engine.class).world();
            loaded(warmWorld, snapshot(populate(warmWorld, 1_000)));
            var world = target.getInstance(Engine.class).world();
            world.trim();
            var input = new DataInputStream(new ByteArrayInputStream(bytes));
            var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
            var thread = Thread.currentThread().threadId();
            var before = GraphLayout.parseInstance(world);
            var held = before.totalSize();

            var start = threads.getThreadAllocatedBytes(thread);
            world.readSnapshot(input);
            var allocated = threads.getThreadAllocatedBytes(thread) - start;

            var afterLayout = GraphLayout.parseInstance(world);
            var footprint = afterLayout.subtract(before).toFootprint();
            var created = afterLayout.totalSize() - held;
            assertThat(world.entityCount()).isEqualTo(ENTITIES);
            assertThat(created).isGreaterThan(ENTITIES * 16L);
            assertThat(allocated).as(footprint).isLessThanOrEqualTo((long) (created * 1.05) + 64 * 1024);
        }
    }

    @Test
    void aWriteAfterTheWorldsFirstAllocatesNothingWithStringsAndEnumsInIt() throws IOException {
        try (var injector = Injectors.create()) {
            var world = injector.getInstance(Engine.class).world();
            for (var i = 0; i < 1_000; i++) {
                var entity = world.create();
                world.add(entity, gauge(i, 0L));
                world.add(entity, hue(world, i, Mood.CALM, "hue " + i, entity));
            }
            var out = new DataOutputStream(OutputStream.nullOutputStream());
            world.writeSnapshot(out);
            var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
            var thread = Thread.currentThread().threadId();

            // The JVM's per-thread count is not exact under load, so a write that reads a non-zero count is measured
            // again, up to three writes in a row, keeping the smallest: a write that allocates still counts every time.
            var allocated = Long.MAX_VALUE;
            for (var window = 0; window < 3 && allocated != 0; window++) {
                var start = threads.getThreadAllocatedBytes(thread);
                world.writeSnapshot(out);
                allocated = Math.min(allocated, threads.getThreadAllocatedBytes(thread) - start);
            }

            assertThat(allocated).isZero();
        }
    }

    // The benchmark's two tables, half the entities each: positions and velocities, and the same with health and a
    // tag.
    private static World populate(World world, int entities) {
        var position = new Pos();
        position.x = 1;
        position.y = 2;
        var velocity = new Vel();
        velocity.x = 3;
        velocity.y = 4;
        var vigor = new Vigor();
        vigor.points = 5;
        var moving = world.template().with(position).with(velocity).build();
        var foes = world.template()
                .with(position)
                .with(velocity)
                .with(vigor)
                .tag(Foe.class)
                .build();
        for (var i = 0; i < entities / 2; i++) {
            world.spawn(moving);
            world.spawn(foes);
        }
        return world;
    }
}
