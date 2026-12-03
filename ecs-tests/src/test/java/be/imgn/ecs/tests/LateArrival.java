package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The same arrivals as `Arrival` without a `@Flush`: they are applied at the end of the tick.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface LateArrival {}
