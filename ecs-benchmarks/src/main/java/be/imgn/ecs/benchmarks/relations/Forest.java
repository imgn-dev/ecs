package be.imgn.ecs.benchmarks.relations;

import be.imgn.ecs.benchmarks.HandWorld;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.Table;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/// The hand-written baselines of `RelationshipBenchmark` in one shape: the same entities and operations as the engine
/// on the engine's own kind of tables (a [HandWorld]), the same reverse indices kept by hand ([Links]), and the same
/// user computations made with reusable instances of the shape.
abstract class Forest {

    static final int LOCAL = 0;
    static final int GLOBAL = 1;
    static final int CHILD_OF = 2;
    static final int DOOM = 3;
    static final int BOUND = 4;

    private static final int INITIAL = 1024;

    private final HandWorld world;
    private final Table roots;
    private final Table children;
    private final Table doomed;
    private final Table doomedChildren;
    private final Table doomedBound;
    private final Links childOf = new Links();
    private final Links bound = new Links();
    private long[] recorded = new long[INITIAL];
    private long[] targets = new long[INITIAL];
    private int recordedCount;
    private long[] worklist = new long[INITIAL];

    Forest(
            ComponentDescriptor local,
            ComponentDescriptor global,
            ComponentDescriptor childOf,
            ComponentDescriptor doom,
            ComponentDescriptor bound) {
        world = new HandWorld(local, global, childOf, doom, bound);
        roots = world.table(1L << LOCAL | 1L << GLOBAL);
        children = world.table(1L << LOCAL | 1L << GLOBAL | 1L << CHILD_OF);
        doomed = world.table(1L << LOCAL | 1L << GLOBAL | 1L << DOOM);
        doomedChildren = world.table(1L << LOCAL | 1L << GLOBAL | 1L << DOOM | 1L << CHILD_OF);
        doomedBound = world.table(1L << LOCAL | 1L << GLOBAL | 1L << DOOM | 1L << BOUND);
    }

    /// Writes a node's position in the world.
    abstract void global(Table table, int row, float x, float y);

    /// Returns a node's local abscissa.
    abstract float localX(Table table, int row);

    /// Returns a node's local ordinate.
    abstract float localY(Table table, int row);

    /// W1's iteration over a table of children.
    abstract void move(Table table, float delta);

    /// Creates entities without components, so the next ones get the indices the engine gives them after the other
    /// shape's entities.
    void skip(int count) {
        for (var i = 0; i < count; i++) {
            world.create(world.table(0L));
        }
    }

    /// The forest of the walking and re-targeting cases: `roots` roots, then each node in creation order given 8
    /// children until there are `n`.
    long[] populateForest(int n, int roots) {
        var nodes = new long[n];
        for (var i = 0; i < n; i++) {
            var table = i < roots ? this.roots : children;
            var entity = world.create(table);
            fill(table, world.rowOf(entity), RelationHost.offsetX(i), RelationHost.offsetY(i), -1);
            if (i >= roots) {
                var parent = nodes[(i - roots) / RelationshipBenchmark.FAN_OUT];
                table.longs(table.column(CHILD_OF))[world.rowOf(entity)] = parent;
                childOf.link(entity, parent);
            }
            nodes[i] = entity;
        }
        return Arrays.copyOf(nodes, roots);
    }

    /// The subtrees of the destroying cases: each a root expiring at its tick and 99 children linked to it.
    long[] populateSubtrees(int count, boolean removing, boolean doomed) {
        var stems = new long[count];
        for (var k = 0; k < count; k++) {
            stems[k] = subtree(doomed ? k % RelationHost.LIFETIME + 1 : -1, k, removing);
        }
        return stems;
    }

    /// Every live entity holding a local position, one line each, sorted: its handle, local and global positions;
    /// the equivalence test builds the same from the engine.
    List<String> digest() {
        var lines = new ArrayList<String>();
        for (var table : world.tables()) {
            if (table.column(LOCAL) < 0) {
                continue;
            }
            var entities = table.entities();
            var local = table.column(LOCAL);
            var global = table.column(GLOBAL);
            for (int row = 0, n = table.size(); row < n; row++) {
                lines.add(line(
                        entities[row],
                        table.floats(local)[row],
                        table.floats(local + 1)[row],
                        table.floats(global)[row],
                        table.floats(global + 1)[row]));
            }
        }
        lines.sort(null);
        return lines;
    }

    /// A line of [#digest()].
    static String line(long entity, float localX, float localY, float globalX, float globalY) {
        return entity + " " + localX + " " + localY + " " + globalX + " " + globalY;
    }

    /// The milestone's `propagate`, from every root.
    void walk() {
        var entities = roots.entities();
        for (int row = 0, n = roots.size(); row < n; row++) {
            visit(entities[row], localX(roots, row), localY(roots, row));
        }
    }

    private void visit(long node, float x, float y) {
        global(world.tableOf(node), world.rowOf(node), x, y);
        for (var child = childOf.first(node); child != 0L; child = childOf.next(child)) {
            var table = world.tableOf(child);
            var row = world.rowOf(child);
            visit(child, x + localX(table, row), y + localY(table, row));
        }
    }

    /// W1's iteration over the children.
    void iterate(float delta) {
        move(children, delta);
    }

    /// `reparent`'s pass, then its re-targets applied: each source unlinked from its old target, its cell written,
    /// and linked at the head of its new target's list, unless the target is unchanged.
    void reparent(int tick, long[] stems) {
        recordedCount = 0;
        var entities = children.entities();
        for (int row = 0, n = children.size(); row < n; row++) {
            var target = RelationHost.reparented(entities[row], tick, stems);
            if (target != 0L) {
                record(entities[row], target);
            }
        }
        for (var k = 0; k < recordedCount; k++) {
            var source = recorded[k];
            var table = world.tableOf(source);
            var cells = table.longs(table.column(CHILD_OF));
            var row = world.rowOf(source);
            if (cells[row] != targets[k]) {
                childOf.unlink(source, cells[row]);
                cells[row] = targets[k];
                childOf.link(source, targets[k]);
            }
        }
    }

    /// `cycle`'s pass, then its buffer applied: each expiring root destroyed with its children (`DESTROY_SOURCE`),
    /// then a new subtree created in its place.
    void cycle(int tick) {
        collect(doomed, tick);
        var count = recordedCount;
        for (var k = 0; k < count; k++) {
            destroyCascading(recorded[k]);
            subtree(tick + RelationHost.LIFETIME, tick, false);
        }
    }

    /// `remove`'s and `sweep`'s passes, then the buffer applied: each expiring root destroyed, its children losing
    /// `Bound` (a row move), a new subtree created in its place, then last tick's orphans destroyed.
    void remove(int tick) {
        collect(doomed, tick);
        var expiring = recordedCount;
        var dooms = doomed.ints(doomed.column(DOOM));
        var entities = doomed.entities();
        for (int row = 0, n = doomed.size(); row < n; row++) {
            if (dooms[row] == 0) {
                record(entities[row], 0L);
            }
        }
        for (var k = 0; k < recordedCount; k++) {
            var entity = recorded[k];
            if (k < expiring) {
                for (var source = bound.first(entity); source != 0L; ) {
                    var after = bound.next(source);
                    bound.unlink(source, entity);
                    world.move(source, doomed);
                    source = after;
                }
                bound.clear(entity);
                world.destroy(entity);
                subtree(tick + RelationHost.LIFETIME, tick, true);
            } else {
                world.destroy(entity);
            }
        }
    }

    /// `world.destroy` of a subtree's root, its children destroyed with it, then a new subtree created in its place.
    long destroyBetweenTicks(long stem, int tick) {
        destroyCascading(stem);
        return subtree(-1, tick, false);
    }

    // The entities of a table whose Doom is this tick, in row order.
    private void collect(Table table, int tick) {
        recordedCount = 0;
        var dooms = table.ints(table.column(DOOM));
        var entities = table.entities();
        for (int row = 0, n = table.size(); row < n; row++) {
            if (dooms[row] == tick) {
                record(entities[row], 0L);
            }
        }
    }

    private void record(long entity, long target) {
        if (recordedCount == recorded.length) {
            recorded = Arrays.copyOf(recorded, recordedCount * 2);
            targets = Arrays.copyOf(targets, recordedCount * 2);
        }
        targets[recordedCount] = target;
        recorded[recordedCount++] = entity;
    }

    // Destroys a target and, first in first out, the sources of its ChildOf list, as the engine's worklist does.
    private void destroyCascading(long target) {
        var head = 0;
        var tail = 0;
        worklist[tail++] = target;
        while (head < tail) {
            var entity = worklist[head++];
            for (var source = childOf.first(entity); source != 0L; source = childOf.next(source)) {
                if (tail == worklist.length) {
                    worklist = Arrays.copyOf(worklist, tail * 2);
                }
                worklist[tail++] = source;
            }
            childOf.clear(entity);
            world.destroy(entity);
        }
    }

    // A root expiring at `expires` (-1: without Doom) and its 99 children, linked to it by ChildOf or Bound.
    private long subtree(int expires, int offset, boolean removing) {
        var rootTable = expires < 0 ? roots : doomed;
        var root = world.create(rootTable);
        fill(rootTable, world.rowOf(root), RelationHost.offsetX(offset), RelationHost.offsetY(offset), expires);
        var childTable = expires < 0 ? children : removing ? doomedBound : doomedChildren;
        var relation = removing ? BOUND : CHILD_OF;
        var links = removing ? bound : childOf;
        for (var i = 1; i < RelationHost.SUBTREE; i++) {
            var child = world.create(childTable);
            var row = world.rowOf(child);
            fill(childTable, row, RelationHost.offsetX(offset), RelationHost.offsetY(offset), expires < 0 ? -1 : 0);
            childTable.longs(childTable.column(relation))[row] = root;
            links.link(child, root);
        }
        return root;
    }

    // Writes a node's local position, its global position at the origin and, unless `expires` is negative, its Doom.
    private static void fill(Table table, int row, float x, float y, int expires) {
        var local = table.column(LOCAL);
        table.floats(local)[row] = x;
        table.floats(local + 1)[row] = y;
        var global = table.column(GLOBAL);
        table.floats(global)[row] = 0;
        table.floats(global + 1)[row] = 0;
        if (expires >= 0) {
            table.ints(table.column(DOOM))[row] = expires;
        }
    }
}
