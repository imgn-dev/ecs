package be.imgn.ecs.benchmarks.iteration;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The phase of [AccessorUpdate] that runs before its main phase.
@PhaseAnnotation(group = AccessorUpdate.class, before = AccessorUpdate.class)
@Target(ElementType.METHOD)
@interface AccessorPreUpdate {}
