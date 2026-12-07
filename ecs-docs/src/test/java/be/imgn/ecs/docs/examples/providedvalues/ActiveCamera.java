package be.imgn.ecs.docs.examples.providedvalues;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

@ValueAnnotation(Camera.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface ActiveCamera {}
