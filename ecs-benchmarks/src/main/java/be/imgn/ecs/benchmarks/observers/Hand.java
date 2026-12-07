package be.imgn.ecs.benchmarks.observers;

import be.imgn.ecs.benchmarks.HandWorld;
import be.imgn.ecs.spi.Table;
import java.util.Arrays;

/// The hand-written baselines of `ObserverBenchmark` in one shape: the same operations on the same kind of arrays as
/// the engine (a [HandWorld] of the engine's own tables), the removed values captured into a side table, and the same
/// user methods called with reusable instances of the shape in batched loops, in the engine's event order: removals
/// and destructions, then creations, then additions.
abstract class Hand {

    static final int MOTE = 0;
    static final int LIFE = 1;
    static final int PARTNER = 2;
    static final int SPECK = 3;

    private static final int INITIAL = 1024;

    private final ObserverHost host;
    private final HandWorld world;
    private final Table plain;
    private final Table linked;
    private final Table companions;
    private final Table root;
    private final Table specks;
    private final Table captured;
    private final Table capturedLinks;
    private long[] expiring = new long[INITIAL];
    private int expiringCount;
    private long[] created = new long[INITIAL];
    private int createdCount;
    private long[] destroyed = new long[INITIAL];
    private int destroyedCount;
    private final long[] loop;

    Hand(ObserverHost host, HandWorld world, int loop) {
        this.host = host;
        this.world = world;
        plain = world.table(1L << MOTE | 1L << LIFE);
        linked = world.table(1L << MOTE | 1L << LIFE | 1L << PARTNER);
        companions = world.table(1L << MOTE);
        root = world.table(0L);
        specks = world.table(1L << SPECK);
        captured = world.detached(1L << MOTE);
        capturedLinks = world.detached(1L << MOTE | 1L << PARTNER);
        this.loop = new long[loop];
    }

    final ObserverHost host() {
        return host;
    }

    final HandWorld world() {
        return world;
    }

    /// Writes a position and a lifetime into a row of a table holding them.
    abstract void fill(Table table, int row, float x, float y, int expires);

    /// Writes a companion's handle into a row of the table of linked entities.
    abstract void link(Table table, int row, long companion);

    /// Writes a position into a row of a table holding `Speck`.
    abstract void fillSpeck(Table table, int row, float x);

    /// Calls `died` for every captured row of a side table.
    abstract void died(Table captured);

    /// Calls `unlink` for every captured row of the side table of linked entities, recording the destroys.
    abstract void unlink(Table captured, long[] into);

    /// Calls `scale` for every created entity.
    abstract void scale(Table table, long[] created, int count);

    /// Creates entities without components, so the next ones get the indices the engine gives them after the
    /// other shape's entities.
    void skip(int count) {
        for (var i = 0; i < count; i++) {
            world.create(root);
        }
    }

    /// The entities of `CHURN_OBSERVED`, as the benchmark creates them in the engine.
    void populate(int n) {
        for (var i = 0; i < n; i++) {
            var entity = world.create(plain);
            fill(plain, world.rowOf(entity), i, -i, i % ObserverHost.LIFETIME + 1);
        }
    }

    /// The entities of `CASCADE`, each with a companion created just before it.
    void populateLinked(int n) {
        for (var i = 0; i < n; i++) {
            var companion = world.create(companions);
            fill(companions, world.rowOf(companion), i, -i, 0);
            var entity = world.create(linked);
            var row = world.rowOf(entity);
            fill(linked, row, i, -i, i % ObserverHost.LIFETIME + 1);
            link(linked, row, companion);
        }
    }

    /// One tick of `CHURN_OBSERVED`: `expire`'s pass, the buffer applied, then the events.
    void churn() {
        var tick = host.tick();
        collect(plain, tick);
        for (var k = 0; k < expiringCount; k++) {
            capture(expiring[k], plain, captured);
            world.destroy(expiring[k]);
            created[k] = spawn(plain, tick);
        }
        createdCount = expiringCount;
        died(captured);
        captured.clear();
        scale(plain, created, createdCount);
    }

    /// One tick of `CASCADE`: `expireLinked`'s pass, the buffer applied, the events, then the companions' destroys the
    /// observer recorded, applied in a second pass, and their events.
    void cascade() {
        var tick = host.tick();
        collect(linked, tick);
        if (destroyed.length < expiringCount) {
            destroyed = new long[expiring.length];
        }
        for (var k = 0; k < expiringCount; k++) {
            capture(expiring[k], linked, capturedLinks);
            world.destroy(expiring[k]);
            var companion = spawn(companions, tick);
            var entity = spawn(linked, tick);
            link(linked, world.rowOf(entity), companion);
            created[k] = entity;
        }
        createdCount = expiringCount;
        died(capturedLinks);
        destroyedCount = capturedLinks.size();
        unlink(capturedLinks, destroyed);
        capturedLinks.clear();
        scale(linked, created, createdCount);
        for (var k = 0; k < destroyedCount; k++) {
            capture(destroyed[k], companions, captured);
            world.destroy(destroyed[k]);
        }
        died(captured);
        captured.clear();
    }

    /// One iteration of `BETWEEN_TICKS`: 1k entities created, `born` called after each, filled with `Speck`, then
    /// destroyed.
    void betweenTicks() {
        for (var i = 0; i < loop.length; i++) {
            var entity = world.create(root);
            host.countBorn();
            var row = world.move(entity, specks);
            fillSpeck(specks, row, i);
            loop[i] = entity;
        }
        for (var entity : loop) {
            world.destroy(entity);
        }
    }

    // The entities whose lifetime ends this tick, in row order, as `expire` records them.
    private void collect(Table table, int tick) {
        var expires = table.ints(table.column(LIFE));
        var entities = table.entities();
        expiringCount = 0;
        for (int row = 0, n = table.size(); row < n; row++) {
            if (expires[row] == tick) {
                if (expiringCount == expiring.length) {
                    expiring = Arrays.copyOf(expiring, expiringCount * 2);
                    created = Arrays.copyOf(created, expiringCount * 2);
                }
                expiring[expiringCount++] = entities[row];
            }
        }
    }

    // Copies an entity's captured components into the side table, before it is destroyed.
    private void capture(long entity, Table from, Table into) {
        var row = into.append(entity);
        var fromRow = world.rowOf(entity);
        into.copyComponent(MOTE, row, from, fromRow);
        if (into == capturedLinks) {
            into.copyComponent(PARTNER, row, from, fromRow);
        }
    }

    // Creates an entity with a position and a lifetime (a companion's is never read) for this tick.
    private long spawn(Table table, int tick) {
        var entity = world.create(table);
        fill(table, world.rowOf(entity), tick, -tick, tick + ObserverHost.LIFETIME);
        return entity;
    }
}
