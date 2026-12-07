package be.imgn.ecs.tests.templates;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of the milestone's waves of goblins, ticked only by the template tests.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Wave {}
