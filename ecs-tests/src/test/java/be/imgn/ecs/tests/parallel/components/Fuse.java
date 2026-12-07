package be.imgn.ecs.tests.parallel.components;

import be.imgn.ecs.Component;

/// Added at a `@Flush` of the failure tests, so an observer that throws runs where that flush is released.
@Component
public interface Fuse {}
