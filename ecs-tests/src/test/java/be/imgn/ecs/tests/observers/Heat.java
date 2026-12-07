package be.imgn.ecs.tests.observers;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The heat of the observer allocation workload, provided once per `@Cycle` tick.
@ValueAnnotation(int.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Heat {}
