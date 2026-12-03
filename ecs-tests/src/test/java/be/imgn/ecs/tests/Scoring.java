package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The systems of hosts that application code shares.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Scoring {}
