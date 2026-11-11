package be.imgn.ecs;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/**
 * Marks a class as a component: plain data stored by the engine in columns, one per instance field.
 *
 * <p>A component is a non-generic, top-level or static nested class extending {@code Object}, with an accessible
 * no-argument constructor and at least one non-private, non-final instance field. {@code ecs-processor} generates its
 * descriptor; the field initializers give the defaults of a new instance.
 *
 * @since 0.1.0
 */
@Retention(CLASS)
@Target(TYPE)
public @interface Component {}
