package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Clerk]: a writer through a store parameter, then readers of its changes.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Records {}
