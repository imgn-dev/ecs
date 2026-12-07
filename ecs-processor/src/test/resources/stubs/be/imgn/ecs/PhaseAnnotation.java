package be.imgn.ecs;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.CLASS)
@Target(ElementType.ANNOTATION_TYPE)
public @interface PhaseAnnotation {
    Class<? extends Annotation> group();

    Class<? extends Annotation>[] before() default {};

    Class<? extends Annotation>[] after() default {};
}
