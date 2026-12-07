package be.imgn.ecs.tests.kinds;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A no-entity system calling an immediate structural store method.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Tampering {}
