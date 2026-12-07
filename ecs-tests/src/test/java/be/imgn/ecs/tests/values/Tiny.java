package be.imgn.ecs.tests.values;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A `byte` value.
@ValueAnnotation(byte.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Tiny {}
