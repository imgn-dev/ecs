package be.imgn.ecs;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.internal.ApiAccess;
import java.lang.annotation.Annotation;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadFactory;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/// The configuration of an engine, bound by default to [#defaults()]; replace it with
/// `Injector.builder().bind(...)`. Immutable: each setting returns a copy.
///
/// @since 0.1.0
public final class EngineConfig {

    private static final int DEFAULT_CURSOR_POOL_DEPTH = 4;
    private static final int MAX_CURSOR_POOL_DEPTH = 32;
    private static final int COMPUTED = -1;
    private static final EngineConfig DEFAULTS =
            new EngineConfig(DEFAULT_CURSOR_POOL_DEPTH, null, 0, Map.of(), Composition.NONE);

    static {
        ApiAccess.configs(new Access());
    }

    private final int cursorPoolDepth;
    private final @Nullable ThreadFactory threadFactory;
    private final int workerCount;
    private final Map<String, Boolean> parallel;
    private final Composition composition;

    private EngineConfig(
            int cursorPoolDepth,
            @Nullable ThreadFactory threadFactory,
            int workerCount,
            Map<String, Boolean> parallel,
            Composition composition) {
        this.cursorPoolDepth = cursorPoolDepth;
        this.threadFactory = threadFactory;
        this.workerCount = workerCount;
        this.parallel = parallel;
        this.composition = composition;
    }

    /// Returns the default configuration: no worker thread, so every system runs on the thread that ticks.
    ///
    /// @return the default configuration, always the same instance
    /// @since 0.1.0
    public static EngineConfig defaults() {
        return DEFAULTS;
    }

    /// Returns a copy with another depth of each query's cursor pool: the number of pooled cursors of one query
    /// that may be in use at once, as nested loops over the same query need. The default is 4.
    ///
    /// @param depth the pool depth, from 1 to 32
    /// @return a copy of this configuration with that depth
    /// @throws IllegalArgumentException if `depth` is below 1 or above 32
    /// @since 0.1.0
    public EngineConfig cursorPoolDepth(int depth) {
        checkArgument(depth >= 1 && depth <= MAX_CURSOR_POOL_DEPTH, "cursorPoolDepth must be from 1 to 32: %s", depth);
        return new EngineConfig(depth, threadFactory, workerCount, parallel, composition);
    }

    /// Returns the depth of each query's cursor pool.
    ///
    /// @return the pool depth, from 1 to 32
    /// @since 0.1.0
    public int cursorPoolDepth() {
        return cursorPoolDepth;
    }

    /// Returns a copy that runs systems on worker threads from a factory, one less than the processors available
    /// when the engine is built ([Runtime#availableProcessors()], read then).
    ///
    /// Providing the factory accepts the parallel contract (see [Reads]): groups not declared
    /// `@GroupingAnnotation(parallel = false)` then run their systems on the workers and the thread that ticks, as
    /// their access allows, and [Parallel] systems split their rows across them. The factory must return new,
    /// unstarted platform threads; the engine starts them when it is built and stops them on [Engine#close()].
    /// A count of 0 behaves exactly like no factory: it is never called.
    ///
    /// @param threadFactory the factory of the worker threads
    /// @return a copy of this configuration with those workers
    /// @throws NullPointerException if `threadFactory` is `null`
    /// @since 0.1.0
    public EngineConfig workers(ThreadFactory threadFactory) {
        requireNonNull(threadFactory, "threadFactory");
        return new EngineConfig(cursorPoolDepth, threadFactory, COMPUTED, parallel, composition);
    }

    /// Returns a copy that runs systems on a number of worker threads from a factory, as
    /// [#workers(ThreadFactory)] does.
    ///
    /// @param threadFactory the factory of the worker threads
    /// @param count the number of workers; 0 behaves exactly like no factory
    /// @return a copy of this configuration with those workers
    /// @throws NullPointerException if `threadFactory` is `null`
    /// @throws IllegalArgumentException if `count` is negative
    /// @since 0.1.0
    public EngineConfig workers(ThreadFactory threadFactory, int count) {
        requireNonNull(threadFactory, "threadFactory");
        checkArgument(count >= 0, "count must not be negative: %s", count);
        return new EngineConfig(cursorPoolDepth, threadFactory, count, parallel, composition);
    }

    /// Returns a copy that overrides whether a group runs its systems in parallel, whatever its
    /// `@GroupingAnnotation(parallel = ...)` declares. A later call for the same group wins. It has no
    /// effect without workers, nor for an annotation no system uses as its group; a phase fails engine build.
    ///
    /// @param group the group annotation
    /// @param parallel `true` to run the group's systems on the workers, `false` to keep them on the thread
    /// that ticks (its [Parallel] systems still split their rows across the workers)
    /// @return a copy of this configuration with that override
    /// @throws NullPointerException if `group` is `null`
    /// @since 0.1.0
    public EngineConfig parallel(Class<? extends Annotation> group, boolean parallel) {
        requireNonNull(group, "group");
        var overrides = new HashMap<>(this.parallel);
        overrides.put(group.getName(), parallel);
        return new EngineConfig(cursorPoolDepth, threadFactory, workerCount, Map.copyOf(overrides), composition);
    }

    /// Returns a copy that builds only the members of the hosts a filter accepts: a host it rejects has none of its
    /// systems or observers built, and is never created (its dependencies must still be bound, since the injector
    /// checks every binding). Every host passes by default. The filter is ANDed with the one already set, so an
    /// application's filter and one a test adds both apply.
    ///
    /// The filter runs once per host when the engine is built.
    ///
    /// @param hosts the filter, given each host class
    /// @return a copy of this configuration with that filter added
    /// @throws NullPointerException if `hosts` is `null`
    /// @since 0.1.0
    public EngineConfig hostFilter(Predicate<? super Class<?>> hosts) {
        requireNonNull(hosts, "hosts");
        var existing = composition.hosts();
        Predicate<Class<?>> combined = existing == null ? hosts::test : host -> existing.test(host) && hosts.test(host);
        return new EngineConfig(
                cursorPoolDepth,
                threadFactory,
                workerCount,
                parallel,
                new Composition(combined, composition.groups(), composition.required()));
    }

    /// Returns a copy that builds only the systems of the groups a filter accepts: a system is built when its
    /// group passes (for a system in a phase, the group of the phase). Standalone systems and observers belong
    /// to no group and pass it; they are filtered by host only. Every group passes by default. The filter is
    /// ANDed with the one already set.
    ///
    /// The filter runs once per system when the engine is built.
    ///
    /// @param groups the filter, given each group annotation
    /// @return a copy of this configuration with that filter added
    /// @throws NullPointerException if `groups` is `null`
    /// @since 0.1.0
    public EngineConfig groupFilter(Predicate<? super Class<? extends Annotation>> groups) {
        requireNonNull(groups, "groups");
        var existing = composition.groups();
        Predicate<Class<? extends Annotation>> combined =
                existing == null ? groups::test : group -> existing.test(group) && groups.test(group);
        return new EngineConfig(
                cursorPoolDepth,
                threadFactory,
                workerCount,
                parallel,
                new Composition(composition.hosts(), combined, composition.required()));
    }

    /// Returns a copy that requires groups to have at least one built system, in the group or in its phases,
    /// active or not: otherwise engine build fails, naming them. It tells a group a filter, a condition or a
    /// missing module emptied from one meant to be empty. The groups add up to those already required.
    ///
    /// A phase is no group: requiring one fails engine build, naming its group.
    ///
    /// @param groups the group annotations
    /// @return a copy of this configuration with those groups required
    /// @throws NullPointerException if `groups` or one of its elements is `null`
    /// @throws IllegalArgumentException if `groups` holds `Standalone.class`, which forms no group
    /// @since 0.1.0
    public EngineConfig requireGroups(Set<Class<? extends Annotation>> groups) {
        requireNonNull(groups, "groups");
        var required = new HashSet<>(composition.required());
        for (var group : groups) {
            requireNonNull(group, "groups contains null");
            checkArgument(
                    group != Standalone.class,
                    "Standalone systems form no group: require the groups of the systems they serve");
            required.add(group);
        }
        return new EngineConfig(
                cursorPoolDepth,
                threadFactory,
                workerCount,
                parallel,
                new Composition(composition.hosts(), composition.groups(), Set.copyOf(required)));
    }

    // The filters, null when none is set, and the required groups.
    private record Composition(
            @Nullable Predicate<? super Class<?>> hosts,
            @Nullable Predicate<? super Class<? extends Annotation>> groups,
            Set<Class<? extends Annotation>> required) {

        static final Composition NONE = new Composition(null, null, Set.of());
    }

    private static final class Access implements ApiAccess.ConfigAccess {

        @Override
        public @Nullable ThreadFactory threadFactory(EngineConfig config) {
            return config.threadFactory;
        }

        @Override
        public int workerCount(EngineConfig config) {
            return config.workerCount;
        }

        @Override
        public Map<String, Boolean> parallel(EngineConfig config) {
            return config.parallel;
        }

        @Override
        public @Nullable Predicate<? super Class<?>> hostFilter(EngineConfig config) {
            return config.composition.hosts();
        }

        @Override
        public @Nullable Predicate<? super Class<? extends Annotation>> groupFilter(EngineConfig config) {
            return config.composition.groups();
        }

        @Override
        public Set<Class<? extends Annotation>> requiredGroups(EngineConfig config) {
            return config.composition.required();
        }
    }
}
