package be.imgn.ecs.tests.modules;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `Painter`, which a server leaves out.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Drawing {}
