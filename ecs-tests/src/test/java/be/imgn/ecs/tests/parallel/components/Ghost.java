package be.imgn.ecs.tests.parallel.components;

import be.imgn.ecs.Component;

/// A component no entity holds until a test says so: the empty `@Parallel` node's.
@Component
public interface Ghost {}
