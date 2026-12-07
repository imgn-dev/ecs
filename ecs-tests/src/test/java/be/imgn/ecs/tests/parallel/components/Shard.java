package be.imgn.ecs.tests.parallel.components;

import be.imgn.ecs.Component;

/// Marks the entities of a second table, so a `@Parallel` system has at least two chunks.
@Component
public interface Shard {}
