package be.imgn.ecs.docs.examples.providedvalues;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

@PhaseAnnotation(group = Frame.class, before = Frame.class)
@Target(ElementType.METHOD)
public @interface PreFrame {}
