package be.imgn.ecs;

/// The configuration of an engine, bound by default to [#defaults()]; replace it with
/// `Injector.builder().bind(...)`.
///
/// @since 0.1.0
public final class EngineConfig {

    private static final EngineConfig DEFAULTS = new EngineConfig();

    private EngineConfig() {}

    /// Returns the default configuration.
    ///
    /// @return the default configuration, always the same instance
    /// @since 0.1.0
    public static EngineConfig defaults() {
        return DEFAULTS;
    }
}
