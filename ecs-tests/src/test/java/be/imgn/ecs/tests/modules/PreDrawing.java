package be.imgn.ecs.tests.modules;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A phase of `Drawing`, before it: a filter keeps or drops its systems with their group.
@PhaseAnnotation(group = Drawing.class, before = Drawing.class)
@Target(ElementType.METHOD)
public @interface PreDrawing {}
