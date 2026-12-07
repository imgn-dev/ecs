package be.imgn.ecs.tests.values;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A `boolean` value.
@ValueAnnotation(boolean.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Flag {}
