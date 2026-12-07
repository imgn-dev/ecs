package be.imgn.ecs.tests.snapshots;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A provided `String`, never part of a snapshot.
@ValueAnnotation(String.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Weather {}
