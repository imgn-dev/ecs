package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The systems whose order across hosts the tests check.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Ordered {}
