package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A parallel group of independent heavy systems and of systems that conflict through a declared key.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Concurrent {}
