package be.imgn.ecs.tests.templates;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of the template tests' scripted and observing systems, ticked only by those tests.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Templating {}
