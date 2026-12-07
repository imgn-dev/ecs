package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Fragility#moved]: a `@Changed` reader that may throw.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Brittle {}
