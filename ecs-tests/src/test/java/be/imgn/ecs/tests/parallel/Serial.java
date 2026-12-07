package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A sequential group holding a `@Parallel` system with a `@Flush`.
@GroupingAnnotation(parallel = false)
@Target(ElementType.METHOD)
public @interface Serial {}
