package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The value of the sequential-equivalence scene, provided each tick and read by a `@Parallel` system.
@ValueAnnotation(float.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Pressure {}
