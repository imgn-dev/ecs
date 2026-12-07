package be.imgn.ecs.tests.changes;

import be.imgn.ecs.PhaseAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The phase of [Physics] after its main phase, as `@PostUpdate` follows `@Update`.
@PhaseAnnotation(group = Physics.class, after = Physics.class)
@Target(ElementType.METHOD)
public @interface PostPhysics {}
