package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A system that uses a store from `World.store` during a tick.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Meddling {}
