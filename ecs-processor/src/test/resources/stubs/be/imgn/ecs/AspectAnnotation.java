package be.imgn.ecs;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.CLASS)
@Target(ElementType.ANNOTATION_TYPE)
public @interface AspectAnnotation {
    Class<?>[] with() default {};

    Class<?>[] without() default {};

    Class<?>[] withAny() default {};
}
