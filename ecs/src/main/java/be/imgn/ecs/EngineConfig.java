package be.imgn.ecs;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.internal.ApiAccess;
import java.lang.annotation.Annotation;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadFactory;
import org.jspecify.annotations.Nullable;

/// The configuration of an engine, bound by default to [#defaults()]; replace it with
/// `Injector.builder().bind(...)`. Immutable: each setting returns a copy.
///
/// @since 0.1.0
public final class EngineConfig {

    private static final int DEFAULT_CURSOR_POOL_DEPTH = 4;
    private static final int MAX_CURSOR_POOL_DEPTH = 32;
    private static final int COMPUTED = -1;
    private static final EngineConfig DEFAULTS = new EngineConfig(DEFAULT_CURSOR_POOL_DEPTH, null, 0, Map.of());

    static {
        ApiAccess.configs(new Access());
    }

    private final int cursorPoolDepth;
    private final @Nullable ThreadFactory threadFactory;
    private final int workerCount;
    private final Map<String, Boolean> parallel;

    private EngineConfig(
            int cursorPoolDepth,
            @Nullable ThreadFactory threadFactory,
            int workerCount,
            Map<String, Boolean> parallel) {
        this.cursorPoolDepth = cursorPoolDepth;
        this.threadFactory = threadFactory;
        this.workerCount = workerCount;
        this.parallel = parallel;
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
        return new EngineConfig(depth, threadFactory, workerCount, parallel);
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
        return new EngineConfig(cursorPoolDepth, threadFactory, COMPUTED, parallel);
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
        return new EngineConfig(cursorPoolDepth, threadFactory, count, parallel);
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
        return new EngineConfig(cursorPoolDepth, threadFactory, workerCount, Map.copyOf(overrides));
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
    }
}
