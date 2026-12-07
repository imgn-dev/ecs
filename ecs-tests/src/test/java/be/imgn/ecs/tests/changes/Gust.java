package be.imgn.ecs.tests.changes;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The strength of the wind, provided by [Weathervane] and changed every tick.
@ValueAnnotation(float.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Gust {}
