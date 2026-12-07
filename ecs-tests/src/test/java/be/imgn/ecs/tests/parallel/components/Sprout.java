package be.imgn.ecs.tests.parallel.components;

import be.imgn.ecs.Component;

/// Added through spawns at a `@Flush`, so an observer runs where that flush is released.
@Component
public interface Sprout {}
