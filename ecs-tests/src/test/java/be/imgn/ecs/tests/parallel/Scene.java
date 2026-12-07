package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The parallel group of the sequential-equivalence scene.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Scene {}
