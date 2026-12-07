package be.imgn.ecs.tests.ordering;

import be.imgn.ecs.PhaseAnnotation;
import be.imgn.ecs.PostUpdate;
import be.imgn.ecs.Update;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A user phase of the shipped update group, after its post-update phase.
@PhaseAnnotation(group = Update.class, after = PostUpdate.class)
@Target(ElementType.METHOD)
public @interface LateUpdate {}
