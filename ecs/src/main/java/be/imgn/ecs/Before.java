package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Runs a system before other systems of its group: an ordering constraint of the group's defined order.
///
/// It takes three forms:
///
/// - `@Before(Movement.class)`: before every system of `Movement` in the same group and phase as this one;
/// - `@Before(value = Effects.class, method = "explode")`: before that precise system, in any phase of the group;
/// - `@Before(method = "collide")`: before that system of the declaring class.
///
/// Targets are recorded by binary name: a constraint naming a class whose module is absent from the engine has no
/// effect. The processor checks every constraint it can see, and the engine checks again when it is built, across
/// modules; a cycle of constraints, phases or both is an error naming the cycle. [After] is the converse.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(METHOD)
@Repeatable(Before.List.class)
public @interface Before {

    /// Returns the target class.
    ///
    /// @return the class whose systems this one runs before; `void.class`, the default, for the declaring class
    /// @since 0.1.0
    Class<?> value() default void.class;

    /// Returns the target system's method name.
    ///
    /// @return the target system's name; `""`, the default, for every system of the class in this system's group
    /// and phase
    /// @since 0.1.0
    String method() default "";

    /// Holds several [Before] constraints on one method.
    ///
    /// @since 0.1.0
    @Retention(CLASS)
    @Target(METHOD)
    @interface List {

        /// Returns the constraints.
        ///
        /// @return the constraints, in declaration order
        /// @since 0.1.0
        Before[] value();
    }
}
