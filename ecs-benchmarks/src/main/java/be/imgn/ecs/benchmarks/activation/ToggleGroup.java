package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of ToggleBenchmark's recording system and the systems it toggles.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface ToggleGroup {}
