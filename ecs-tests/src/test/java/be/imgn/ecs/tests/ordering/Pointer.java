package be.imgn.ecs.tests.ordering;

import be.imgn.ecs.PhaseAnnotation;
import be.imgn.ecs.Render;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A phase of the render group after the empty overlay phase only.
@PhaseAnnotation(group = Render.class, after = Overlay.class)
@Target(ElementType.METHOD)
public @interface Pointer {}
