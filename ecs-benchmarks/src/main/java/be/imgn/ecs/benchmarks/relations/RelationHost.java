package be.imgn.ecs.benchmarks.relations;

import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Commands;
import be.imgn.ecs.Delta;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.RelationStore;
import be.imgn.ecs.Store;
import be.imgn.ecs.Without;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Bound;
import be.imgn.ecs.benchmarks.components.Doom;
import be.imgn.ecs.benchmarks.components.DoomFields;
import be.imgn.ecs.benchmarks.components.Global;
import be.imgn.ecs.benchmarks.components.GlobalFields;
import be.imgn.ecs.benchmarks.components.Local;
import be.imgn.ecs.benchmarks.components.LocalFields;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The systems of `RelationshipBenchmark`: the milestone's `propagate` walking each tree from its root, W1's
/// iteration with `@Read ChildOf`, re-targeting, and the destruction and respawn of subtrees, in each shape.
@Singleton
final class RelationHost {

    /// The entities of a subtree: a root and its direct children.
    static final int SUBTREE = 100;

    /// The ticks a subtree lives: one in this many expires per tick.
    static final int LIFETIME = 100;

    private static final int SPAN_X = 7;
    private static final int SPAN_Y = 5;

    private final Local local;
    private final Global global;
    private final Doom doom;
    private final LocalFields localFields = new LocalFields();
    private final GlobalFields globalFields = new GlobalFields();
    private final DoomFields doomFields = new DoomFields();
    private final ChildOf childOf = new ChildOf();
    private final Bound bound = new Bound();
    private long[] roots = new long[0];
    private long[] fieldRoots = new long[0];
    private int tick;

    @Inject
    RelationHost(World world) {
        local = world.newValue(Local.class);
        global = world.newValue(Global.class);
        doom = world.newValue(Doom.class);
    }

    /// The local abscissa of entity `i` (or of the entities created at tick `i`): small, varied offsets.
    static float offsetX(int i) {
        return i % SPAN_X;
    }

    /// The local ordinate of entity `i` (or of the entities created at tick `i`).
    static float offsetY(int i) {
        return i % SPAN_Y;
    }

    /// Starts the next tick, which the re-targeting and expiring systems read.
    void advance() {
        tick++;
    }

    int tick() {
        return tick;
    }

    /// The roots the re-targeting systems choose new parents from, in each shape.
    void roots(long[] roots, long[] fieldRoots) {
        this.roots = roots.clone();
        this.fieldRoots = fieldRoots.clone();
    }

    /// The parent entity `entity` is re-targeted to this tick, if it is one of the 1 % re-targeted.
    static long reparented(long entity, int tick, long[] roots) {
        var index = (int) entity;
        return index % LIFETIME == tick % LIFETIME ? roots[(tick + index) % roots.length] : 0L;
    }

    @Groups.WalkAccessor
    @Without(ChildOf.class)
    void propagate(
            @Read Local root,
            @EntityId long entity,
            @Read RelationStore<ChildOf> children,
            @Read Store<Local> locals,
            Store<Global> globals) {
        visit(entity, root.x(), root.y(), children, locals, globals);
    }

    private void visit(
            long node, float x, float y, RelationStore<ChildOf> children, Store<Local> locals, Store<Global> globals) {
        global.x(x);
        global.y(y);
        globals.write(node, global);
        for (long child = children.firstSource(node); child != 0L; child = children.nextSource(child)) {
            locals.read(child, local);
            visit(child, x + local.x(), y + local.y(), children, locals, globals);
        }
    }

    @Groups.WalkField
    @Without(ChildOf.class)
    void propagateFields(
            @Read LocalFields root,
            @EntityId long entity,
            @Read RelationStore<ChildOf> children,
            @Read Store<LocalFields> locals,
            Store<GlobalFields> globals) {
        visitFields(entity, root.x, root.y, children, locals, globals);
    }

    private void visitFields(
            long node,
            float x,
            float y,
            RelationStore<ChildOf> children,
            Store<LocalFields> locals,
            Store<GlobalFields> globals) {
        globalFields.x = x;
        globalFields.y = y;
        globals.write(node, globalFields);
        for (long child = children.firstSource(node); child != 0L; child = children.nextSource(child)) {
            locals.read(child, localFields);
            visitFields(child, x + localFields.x, y + localFields.y, children, locals, globals);
        }
    }

    @Groups.IterateAccessor
    void move(Local local, @Read Global global, @Read ChildOf parent, @Delta float delta) {
        local.x(local.x() + global.x() * delta);
        local.y(local.y() + global.y() * delta);
    }

    @Groups.IterateField
    void moveFields(LocalFields local, @Read GlobalFields global, @Read ChildOf parent, @Delta float delta) {
        local.x += global.x * delta;
        local.y += global.y * delta;
    }

    @Groups.ReparentAccessor
    void reparent(
            @Read Local local, @Read ChildOf parent, @EntityId long entity, Commands commands, Store<ChildOf> parents) {
        var target = reparented(entity, tick, roots);
        if (target != 0L) {
            childOf.parent = target;
            parents.add(commands, entity, childOf);
        }
    }

    @Groups.ReparentField
    void reparentFields(
            @Read LocalFields local,
            @Read ChildOf parent,
            @EntityId long entity,
            Commands commands,
            Store<ChildOf> parents) {
        var target = reparented(entity, tick, fieldRoots);
        if (target != 0L) {
            childOf.parent = target;
            parents.add(commands, entity, childOf);
        }
    }

    @Groups.CycleAccessor
    void cycle(
            @Read Doom current,
            @EntityId long entity,
            Commands commands,
            Store<Local> locals,
            Store<Global> globals,
            Store<Doom> dooms,
            Store<ChildOf> parents) {
        if (current.expires() == tick) {
            commands.destroy(entity);
            var root = commands.create();
            local.x(offsetX(tick));
            local.y(offsetY(tick));
            doom.expires(tick + LIFETIME);
            locals.add(commands, root, local);
            globals.add(commands, root, global);
            dooms.add(commands, root, doom);
            doom.expires(0);
            childOf.parent = root;
            for (var i = 1; i < SUBTREE; i++) {
                var child = commands.create();
                locals.add(commands, child, local);
                globals.add(commands, child, global);
                dooms.add(commands, child, doom);
                parents.add(commands, child, childOf);
            }
        }
    }

    @Groups.CycleField
    void cycleFields(
            @Read DoomFields current,
            @EntityId long entity,
            Commands commands,
            Store<LocalFields> locals,
            Store<GlobalFields> globals,
            Store<DoomFields> dooms,
            Store<ChildOf> parents) {
        if (current.expires == tick) {
            commands.destroy(entity);
            var root = commands.create();
            localFields.x = offsetX(tick);
            localFields.y = offsetY(tick);
            doomFields.expires = tick + LIFETIME;
            locals.add(commands, root, localFields);
            globals.add(commands, root, globalFields);
            dooms.add(commands, root, doomFields);
            doomFields.expires = 0;
            childOf.parent = root;
            for (var i = 1; i < SUBTREE; i++) {
                var child = commands.create();
                locals.add(commands, child, localFields);
                globals.add(commands, child, globalFields);
                dooms.add(commands, child, doomFields);
                parents.add(commands, child, childOf);
            }
        }
    }

    @Groups.RemoveAccessor
    void remove(
            @Read Doom current,
            @EntityId long entity,
            Commands commands,
            Store<Local> locals,
            Store<Global> globals,
            Store<Doom> dooms,
            Store<Bound> bounds) {
        if (current.expires() == tick) {
            commands.destroy(entity);
            var root = commands.create();
            local.x(offsetX(tick));
            local.y(offsetY(tick));
            doom.expires(tick + LIFETIME);
            locals.add(commands, root, local);
            globals.add(commands, root, global);
            dooms.add(commands, root, doom);
            doom.expires(0);
            bound.target = root;
            for (var i = 1; i < SUBTREE; i++) {
                var child = commands.create();
                locals.add(commands, child, local);
                globals.add(commands, child, global);
                dooms.add(commands, child, doom);
                bounds.add(commands, child, bound);
            }
        }
    }

    @Groups.RemoveField
    void removeFields(
            @Read DoomFields current,
            @EntityId long entity,
            Commands commands,
            Store<LocalFields> locals,
            Store<GlobalFields> globals,
            Store<DoomFields> dooms,
            Store<Bound> bounds) {
        if (current.expires == tick) {
            commands.destroy(entity);
            var root = commands.create();
            localFields.x = offsetX(tick);
            localFields.y = offsetY(tick);
            doomFields.expires = tick + LIFETIME;
            locals.add(commands, root, localFields);
            globals.add(commands, root, globalFields);
            dooms.add(commands, root, doomFields);
            doomFields.expires = 0;
            bound.target = root;
            for (var i = 1; i < SUBTREE; i++) {
                var child = commands.create();
                locals.add(commands, child, localFields);
                globals.add(commands, child, globalFields);
                dooms.add(commands, child, doomFields);
                bounds.add(commands, child, bound);
            }
        }
    }

    // The sources that lost their `Bound` when their target was destroyed: destroyed the next tick, so the population
    // stays steady.
    @Groups.RemoveAccessor
    @Without(Bound.class)
    void sweep(@Read Doom current, @EntityId long entity, Commands commands) {
        if (current.expires() == 0) {
            commands.destroy(entity);
        }
    }

    @Groups.RemoveField
    @Without(Bound.class)
    void sweepFields(@Read DoomFields current, @EntityId long entity, Commands commands) {
        if (current.expires == 0) {
            commands.destroy(entity);
        }
    }
}
