package be.imgn.ecs.tests.values;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// Another group, whose systems read the latest values provided elsewhere.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Probe {}
