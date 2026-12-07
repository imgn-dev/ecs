package be.imgn.ecs.tests.values;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A reference value whose provider never declares `null`: its consumers take it non-`@Nullable`.
@ValueAnnotation(Weather.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Forecast {}
