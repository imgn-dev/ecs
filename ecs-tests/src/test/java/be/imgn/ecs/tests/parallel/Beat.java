package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A value provided in `@Fanout` and read there and in `@Concurrent`.
@ValueAnnotation(int.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Beat {}
