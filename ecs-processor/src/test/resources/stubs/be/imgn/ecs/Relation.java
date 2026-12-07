package be.imgn.ecs;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface Relation {
    OnTargetDestroyed onTargetDestroyed() default OnTargetDestroyed.REMOVE;
}
