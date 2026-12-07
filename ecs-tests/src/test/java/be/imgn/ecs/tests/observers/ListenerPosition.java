package be.imgn.ecs.tests.observers;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The position of the listener, provided once per `@Vigil` tick.
@ValueAnnotation(Vec2.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface ListenerPosition {}
