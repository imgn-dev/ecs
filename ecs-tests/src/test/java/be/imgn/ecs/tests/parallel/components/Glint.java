package be.imgn.ecs.tests.parallel.components;

import be.imgn.ecs.Component;

/// Spawned at a `@Flush` of the zero-allocation workload with workers, observed, then destroyed on the next tick.
@Component
public interface Glint {}
