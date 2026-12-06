package be.imgn.ecs.tests;

import be.imgn.ecs.AspectAnnotation;
import be.imgn.ecs.tests.components.Dead;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Frozen;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The milestone's reusable aspect: enemies neither frozen nor dead.
@AspectAnnotation(
        with = Enemy.class,
        without = {Frozen.class, Dead.class})
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface ActiveEnemy {}
