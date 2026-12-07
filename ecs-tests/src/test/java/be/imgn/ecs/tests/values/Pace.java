package be.imgn.ecs.tests.values;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The beat of an interval provider, stored only on the ticks it runs.
@ValueAnnotation(int.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Pace {}
