package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Sentries]: readers that run on their own schedules.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Vigil {}
