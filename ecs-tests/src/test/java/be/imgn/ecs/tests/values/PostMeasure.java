package be.imgn.ecs.tests.values;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The phase of `@Measure` after its main phase, whose systems read the values provided before.
@PhaseAnnotation(group = Measure.class, after = Measure.class)
@Target(ElementType.METHOD)
public @interface PostMeasure {}
