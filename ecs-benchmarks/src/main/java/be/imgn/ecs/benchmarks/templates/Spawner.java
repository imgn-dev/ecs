package be.imgn.ecs.benchmarks.templates;

import be.imgn.ecs.benchmarks.HandWorld;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.Table;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/// The hand-written baselines of `TemplateBenchmark` in one shape: rows inserted by hand into the engine's own kind of
/// tables (a [HandWorld]), one cell copy per column from a one-row source, entity records updated, and the per-spawn
/// position written through a reusable instance of the shape; for the observed case, the stamp columns of the
/// inserted rows and of the per-spawn overwrite written too, and the observer method called in one batched loop.
abstract class Spawner {

    static final int PLACE = 0;
    static final int PACE = 1;
    static final int VITAL = 2;
    static final int LOOK = 3;
    static final int HOSTILE = 4;
    static final int FLYING = 5;

    private static final long ALL = (1L << (FLYING + 1)) - 1;
    private static final int INITIAL = 1024;

    private final HandWorld world;
    private final Table target;
    private final Table template;
    private final boolean observed;
    private long[] recorded = new long[INITIAL];
    private final long[] spawned = new long[TemplateHost.SPAWNS];
    private int stamp;

    Spawner(ComponentDescriptor[] descriptors, boolean observed) {
        world = new HandWorld(descriptors);
        target = world.table(ALL);
        template = world.detached(ALL);
        this.observed = observed;
        var row = template.append(0L);
        template.floats(template.column(PACE))[row] = 1;
        template.ints(template.column(VITAL))[row] = TemplateHost.POINTS;
        template.references(template.column(LOOK))[row] = TemplateHost.IMAGE;
        if (observed) {
            target.track(PLACE, 0);
        }
    }

    /// Writes the per-spawn position into a row of the target table.
    abstract void place(Table table, int row, float x, float y);

    /// Calls the observer for every spawned entity.
    abstract void ward(Table table, long[] spawned, int count);

    /// Creates entities without components, so the next ones get the indices the engine gives them after the other
    /// shape's entities.
    void skip(int count) {
        for (var i = 0; i < count; i++) {
            world.create(world.table(0L));
        }
    }

    /// The population, as the benchmark spawns it in the engine: entity `i` born at tick `i % 100 - 99`.
    long[] populate(int n) {
        var entities = new long[n];
        for (var i = 0; i < n; i++) {
            entities[i] = spawn(i, i % TemplateHost.LIFETIME - (TemplateHost.LIFETIME - 1));
        }
        return entities;
    }

    /// `cull`'s and `spawn`'s passes, then the buffer applied: the expired entities destroyed, then the spawns.
    void spawnCommands(int tick) {
        var count = 0;
        var born = target.floats(target.column(PLACE) + 1);
        var entities = target.entities();
        for (int row = 0, n = target.size(); row < n; row++) {
            if (TemplateHost.expired(born[row], tick)) {
                if (count == recorded.length) {
                    recorded = Arrays.copyOf(recorded, count * 2);
                }
                recorded[count++] = entities[row];
            }
        }
        for (var k = 0; k < count; k++) {
            world.destroy(recorded[k]);
        }
        stamp++;
        for (var k = 0; k < TemplateHost.SPAWNS; k++) {
            spawned[k] = spawn(k, tick);
        }
        if (observed) {
            ward(target, spawned, TemplateHost.SPAWNS);
        }
    }

    /// The same between ticks: the oldest entities of a ring destroyed, then as many spawned in their slots.
    int spawnWorld(int tick, long[] ring, int next) {
        for (var k = 0; k < TemplateHost.SPAWNS; k++) {
            world.destroy(ring[next + k]);
        }
        for (var k = 0; k < TemplateHost.SPAWNS; k++) {
            ring[next + k] = spawn(k, tick);
        }
        return (next + TemplateHost.SPAWNS) % ring.length;
    }

    // One row inserted, the template's cells copied into it, then the per-spawn position written.
    private long spawn(float x, float y) {
        var entity = world.create(target);
        var row = world.rowOf(entity);
        target.copyRow(row, template, 0);
        if (observed) {
            var added = target.addedStamps(PLACE);
            var changed = target.changedStamps(PLACE);
            if (added != null && changed != null) {
                added[row] = stamp;
                changed[row] = stamp;
            }
        }
        place(target, row, x, y);
        return entity;
    }

    /// Every live entity, one line each, sorted: its handle and position; the equivalence test builds the same from
    /// the engine.
    List<String> digest() {
        var lines = new ArrayList<String>();
        var place = target.column(PLACE);
        var entities = target.entities();
        for (int row = 0, n = target.size(); row < n; row++) {
            lines.add(line(entities[row], target.floats(place)[row], target.floats(place + 1)[row]));
        }
        lines.sort(null);
        return lines;
    }

    /// A line of [#digest()].
    static String line(long entity, float x, float y) {
        return entity + " " + x + " " + y;
    }
}
