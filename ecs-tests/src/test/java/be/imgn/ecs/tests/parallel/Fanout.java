package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A parallel group of `@Parallel` systems, a `@Flush` releasing an observer, handles and provided values.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Fanout {}
