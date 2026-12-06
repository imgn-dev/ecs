package be.imgn.ecs;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;

/// The configuration of an engine, bound by default to [#defaults()]; replace it with
/// `Injector.builder().bind(...)`. Immutable: each setting returns a copy.
///
/// @since 0.1.0
public final class EngineConfig {

    private static final int DEFAULT_CURSOR_POOL_DEPTH = 4;
    private static final int MAX_CURSOR_POOL_DEPTH = 32;
    private static final EngineConfig DEFAULTS = new EngineConfig(DEFAULT_CURSOR_POOL_DEPTH);

    private final int cursorPoolDepth;

    private EngineConfig(int cursorPoolDepth) {
        this.cursorPoolDepth = cursorPoolDepth;
    }

    /// Returns the default configuration.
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
        return new EngineConfig(depth);
    }

    /// Returns the depth of each query's cursor pool.
    ///
    /// @return the pool depth, from 1 to 32
    /// @since 0.1.0
    public int cursorPoolDepth() {
        return cursorPoolDepth;
    }
}
