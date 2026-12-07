package be.imgn.ecs.benchmarks.iteration;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The phase of [AccessorUpdate] that runs after its main phase.
@PhaseAnnotation(group = AccessorUpdate.class, after = AccessorUpdate.class)
@Target(ElementType.METHOD)
@interface AccessorPostUpdate {}
