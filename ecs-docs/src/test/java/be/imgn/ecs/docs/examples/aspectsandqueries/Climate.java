package be.imgn.ecs.docs.examples.aspectsandqueries;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Climate {}
