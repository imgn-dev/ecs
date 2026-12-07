package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A parallel group of `@Parallel` nodes with no rows, inactive or not firing, between a recorder and a reader.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Empty {}
