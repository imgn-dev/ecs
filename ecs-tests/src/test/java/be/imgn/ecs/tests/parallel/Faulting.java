package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Added;
import be.imgn.ecs.After;
import be.imgn.ecs.Changed;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Flush;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.Parallel;
import be.imgn.ecs.Read;
import be.imgn.ecs.Reads;
import be.imgn.ecs.Template;
import be.imgn.ecs.tests.parallel.components.Fuse;
import be.imgn.ecs.tests.parallel.components.Grain;
import be.imgn.ecs.tests.parallel.components.Heat;
import be.imgn.ecs.tests.parallel.components.Speed;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;

/// Systems of `@Faults` running scripts that throw on demand, and the scripts of [Primary] and [Secondary], two
/// independent systems: a successor of the first, a `@Parallel` system over grain rows, the switch of [Witness],
/// which creates an entity each tick, a `@Flush` spawning a fuse whose observer may throw, Milestone 7's `@Added`
/// system then `@Changed`
/// reader, and a `@Parallel` writer of heat whose `@Changed` reader is in `@Audit`.
@Singleton
public final class Faulting {

    private final List<String> log = Collections.synchronizedList(new ArrayList<>());
    private final Set<Long> scorched = ConcurrentHashMap.newKeySet();
    private final List<Long> changed = Collections.synchronizedList(new ArrayList<>());
    private volatile @Nullable Runnable first;
    private volatile @Nullable Runnable second;
    private volatile @Nullable RowScript rows;
    private volatile @Nullable Runnable added;
    private volatile @Nullable RowScript heats;
    private volatile @Nullable Runnable blown;
    private volatile @Nullable Template fuse;
    private volatile boolean creating;

    /// Creates the host.
    @Inject
    public Faulting() {}

    /// Sets what the two independent systems run.
    ///
    /// @param first the script of the first, or `null`
    /// @param second the script of the second, or `null`
    public void systems(@Nullable Runnable first, @Nullable Runnable second) {
        this.first = first;
        this.second = second;
    }

    /// Sets what the `@Parallel` system runs on each grain row.
    ///
    /// @param rows the script, or `null`
    public void rows(@Nullable RowScript rows) {
        this.rows = rows;
    }

    /// Sets what the `@Added(Heat.class)` system runs.
    ///
    /// @param added the script, or `null`
    public void added(@Nullable Runnable added) {
        this.added = added;
    }

    /// Sets what the `@Parallel` heat writer runs on each row, after it raised the heat.
    ///
    /// @param heats the script, or `null`
    public void heats(@Nullable RowScript heats) {
        this.heats = heats;
    }

    /// Makes the creating system create an entity each tick, and the `@Flush` spawn a fuse whose observer runs a
    /// script.
    ///
    /// @param fuse a template holding `Fuse`, or `null` for no fuse
    /// @param blown the observer's script, or `null`
    public void create(@Nullable Template fuse, @Nullable Runnable blown) {
        this.fuse = fuse;
        this.blown = blown;
        creating = true;
    }

    /// Returns what ran: the successor's runs and the observer's.
    ///
    /// @return a copy of the log
    public List<String> log() {
        synchronized (log) {
            return List.copyOf(log);
        }
    }

    /// Returns the entities the `@Changed(Speed.class)` reader saw, over all its runs.
    ///
    /// @return a copy of the entities
    public List<Long> changed() {
        synchronized (changed) {
            return List.copyOf(changed);
        }
    }

    /// Returns the entities the `@Changed(Heat.class)` reader of `@Audit` saw.
    ///
    /// @return the entities
    public Set<Long> scorched() {
        return scorched;
    }

    boolean creating() {
        return creating;
    }

    void first() {
        run(first);
    }

    void second() {
        run(second);
    }

    @Faults
    @After(value = Primary.class, method = "first")
    @Reads({})
    void successor() {
        if (first != null) {
            log.add("successor");
        }
    }

    @Faults
    @Parallel
    void chunked(@Read Grain grain) {
        var script = rows;
        if (script != null) {
            script.row(grain.value());
        }
    }

    @Faults
    @Flush
    void release(Commands commands) {
        var template = fuse;
        if (template != null) {
            commands.spawn(template);
        }
    }

    @Faults
    @Added(Heat.class)
    void heated(@Read Heat heat) {
        run(added);
    }

    @Faults
    @Changed(Speed.class)
    @After(method = "heated")
    void sped(@Read Speed speed, @EntityId long entity) {
        changed.add(entity);
    }

    @Faults
    @Parallel
    void scorch(Heat heat, @EntityId long entity) {
        var script = heats;
        if (script != null) {
            heat.heat(heat.heat() + 1);
            script.row((int) entity);
        }
    }

    @Audit
    @Changed(Heat.class)
    void audit(@Read Heat heat, @EntityId long entity) {
        scorched.add(entity);
    }

    @OnAdd(Fuse.class)
    void blown(@EntityId long entity) {
        log.add("blown");
        run(blown);
    }

    private static void run(@Nullable Runnable script) {
        if (script != null) {
            script.run();
        }
    }

    /// What a `@Parallel` system runs on a row.
    @FunctionalInterface
    public interface RowScript {

        /// Runs on a row.
        ///
        /// @param value the row's grain value, or the entity's index for the heat writer
        void row(int value);
    }
}
