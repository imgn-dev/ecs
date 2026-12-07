package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Broadphase], whose `move` runs in its phase [PostPhysics].
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Physics {}
