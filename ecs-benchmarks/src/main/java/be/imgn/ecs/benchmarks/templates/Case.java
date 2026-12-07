package be.imgn.ecs.benchmarks.templates;

/// The cases of `TemplateBenchmark`.
public enum Case {
    /// 1 % of 100k entities destroyed and 1k spawned per tick through `commands.spawn`, each with its own position.
    SPAWN_COMMANDS,
    /// The same between ticks, through `world.spawn` and the world's store.
    SPAWN_WORLD,
    /// The same entities built with `commands.create()` and six adds.
    SPAWN_VERSUS_ADDS,
    /// `SPAWN_COMMANDS` with the position tracked and an `@OnAdd` observer of the hit points.
    SPAWN_OBSERVED_TRACKED
}
