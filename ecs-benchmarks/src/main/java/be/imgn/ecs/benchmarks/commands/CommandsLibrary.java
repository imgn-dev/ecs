package be.imgn.ecs.benchmarks.commands;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `CommandsBenchmark`'s three systems.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface CommandsLibrary {}
