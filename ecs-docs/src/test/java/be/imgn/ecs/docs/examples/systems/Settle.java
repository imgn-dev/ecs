package be.imgn.ecs.docs.examples.systems;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

@PhaseAnnotation(group = Physics.class, after = Physics.class)
@Target(ElementType.METHOD)
public @interface Settle {}
