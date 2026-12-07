package be.imgn.ecs.docs.examples.handlesandactivation;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

@PhaseAnnotation(group = Sim.class, after = Sim.class)
@Target(ElementType.METHOD)
public @interface PostSim {}
