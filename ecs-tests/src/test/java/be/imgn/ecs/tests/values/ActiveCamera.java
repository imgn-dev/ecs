package be.imgn.ecs.tests.values;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The camera a scene renders through, if any: provided by a standalone system, ticked when the scene changes.
@ValueAnnotation(Camera.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface ActiveCamera {}
