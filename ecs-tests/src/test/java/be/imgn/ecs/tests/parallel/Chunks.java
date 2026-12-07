package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A parallel group passing provisional handles between chunks and between unordered systems.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Chunks {}
