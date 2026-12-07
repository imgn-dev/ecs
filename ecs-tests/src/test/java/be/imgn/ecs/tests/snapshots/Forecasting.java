package be.imgn.ecs.tests.snapshots;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of the forecast's provider, ticked apart from its consumer.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Forecasting {}
