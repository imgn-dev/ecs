package be.imgn.ecs.docs.examples.scheduling;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

@PhaseAnnotation(group = Simulation.class, before = Simulation.class)
@Target(ElementType.METHOD)
public @interface Sense {}
