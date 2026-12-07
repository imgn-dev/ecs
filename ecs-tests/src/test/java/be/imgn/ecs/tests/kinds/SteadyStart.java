package be.imgn.ecs.tests.kinds;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The phase before the steady group's main phase.
@PhaseAnnotation(group = Steady.class, before = Steady.class)
@Target(ElementType.METHOD)
public @interface SteadyStart {}
