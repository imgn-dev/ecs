package be.imgn.ecs.tests.values;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group whose providers serve every primitive kind and a reference, with a phase after it.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Measure {}
