package be.imgn.ecs.docs.examples.parallelism;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

@GroupingAnnotation(parallel = false)
@Target(ElementType.METHOD)
public @interface Draw {}
