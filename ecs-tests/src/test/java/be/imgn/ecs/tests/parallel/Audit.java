package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of a `@Changed` reader ticked after a failed tick of [Faults].
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Audit {}
