package be.imgn.ecs.tests.activation;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A phase of [Switched], before its main phase.
@PhaseAnnotation(group = Switched.class, before = Switched.class)
@Target(ElementType.METHOD)
public @interface PreSwitched {}
