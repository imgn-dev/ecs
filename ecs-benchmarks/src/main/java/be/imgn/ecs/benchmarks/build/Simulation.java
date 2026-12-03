package be.imgn.ecs.benchmarks.build;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The fixture's group.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface Simulation {}
