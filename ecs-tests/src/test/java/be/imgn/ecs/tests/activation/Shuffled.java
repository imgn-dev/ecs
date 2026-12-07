package be.imgn.ecs.tests.activation;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// Interleaved hosts, ordered by constraints and the tie-break, toggled at random.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Shuffled {}
