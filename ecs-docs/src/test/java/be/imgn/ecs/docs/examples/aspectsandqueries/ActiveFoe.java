package be.imgn.ecs.docs.examples.aspectsandqueries;

import be.imgn.ecs.AspectAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

@AspectAnnotation(
        withAny = {Enemy.class, Boss.class},
        without = Frozen.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface ActiveFoe {}
