package be.imgn.ecs.tests.kinds;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// Interval systems with an interval of 0.375, exactly representable.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Measured {}
