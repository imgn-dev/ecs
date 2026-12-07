package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The sequential counterpart of [Empty].
@GroupingAnnotation(parallel = false)
@Target(ElementType.METHOD)
public @interface Hollow {}
