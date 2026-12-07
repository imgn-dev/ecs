package be.imgn.ecs.tests.values;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A group whose one interval system requires a non-`@Nullable` reference value.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Rarely {}
