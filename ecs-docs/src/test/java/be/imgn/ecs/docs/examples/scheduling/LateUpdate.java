package be.imgn.ecs.docs.examples.scheduling;

import be.imgn.ecs.PhaseAnnotation;
import be.imgn.ecs.PostUpdate;
import be.imgn.ecs.Update;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

@PhaseAnnotation(group = Update.class, after = PostUpdate.class)
@Target(ElementType.METHOD)
public @interface LateUpdate {}
