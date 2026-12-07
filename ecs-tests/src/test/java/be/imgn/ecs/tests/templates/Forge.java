package be.imgn.ecs.tests.templates;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of the template allocation workload, ticked only by its test.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Forge {}
