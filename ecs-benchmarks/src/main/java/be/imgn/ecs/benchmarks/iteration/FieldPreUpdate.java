package be.imgn.ecs.benchmarks.iteration;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The phase of [FieldUpdate] that runs before its main phase.
@PhaseAnnotation(group = FieldUpdate.class, before = FieldUpdate.class)
@Target(ElementType.METHOD)
@interface FieldPreUpdate {}
