package be.imgn.ecs.tests.relations;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of the milestone's `Transforms` (its `@PostUpdate` in the milestone), ticked only by the relationship
/// tests.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Layout {}
