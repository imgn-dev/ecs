package be.imgn.ecs.tests.values;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The phase of `@Frame` before its main phase, where the render alpha is provided.
@PhaseAnnotation(group = Frame.class, before = Frame.class)
@Target(ElementType.METHOD)
public @interface PreFrame {}
