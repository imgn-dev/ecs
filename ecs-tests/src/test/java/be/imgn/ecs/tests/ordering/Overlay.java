package be.imgn.ecs.tests.ordering;

import be.imgn.ecs.PhaseAnnotation;
import be.imgn.ecs.PostRender;
import be.imgn.ecs.Render;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A phase of the render group with no system, after its post-render phase.
@PhaseAnnotation(group = Render.class, after = PostRender.class)
@Target(ElementType.METHOD)
public @interface Overlay {}
