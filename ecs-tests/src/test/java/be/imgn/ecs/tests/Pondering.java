package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A system selecting the active enemies, without `bury` in its group.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Pondering {}
