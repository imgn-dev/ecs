package be.imgn.ecs.tests.values;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A `short` value.
@ValueAnnotation(short.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Small {}
