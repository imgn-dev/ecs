package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A system nesting pooled loops over one query.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Pairing {}
