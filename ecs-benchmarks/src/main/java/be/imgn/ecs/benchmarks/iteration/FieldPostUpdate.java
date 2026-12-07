package be.imgn.ecs.benchmarks.iteration;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The phase of [FieldUpdate] that runs after its main phase.
@PhaseAnnotation(group = FieldUpdate.class, after = FieldUpdate.class)
@Target(ElementType.METHOD)
@interface FieldPostUpdate {}
