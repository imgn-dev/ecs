package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The tick number of the zero-allocation workload with workers, provided each tick.
@ValueAnnotation(int.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Phase {}
