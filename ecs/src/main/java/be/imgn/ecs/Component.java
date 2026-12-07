package be.imgn.ecs;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Marks a type as a component: data the engine stores in columns, one per stored member.
///
/// A component is any class or interface that is not `final` (so neither a record nor an enum). Its stored members
/// are its abstract accessor pairs (`T x()` with `void x(T)`) and its instance fields of any visibility,
/// `transient` ones included, declared in it or inherited from a supertype that is not a component; a class may mix
/// both. Static fields are not stored, and concrete methods are left as written. A component must not be generic,
/// inner, local, sealed or private, nor extend or implement another component; a `final` instance field, an
/// abstract method that is not an accessor pair, and a member whose name starts with `$` are compile errors.
///
/// `ecs-processor` generates a subclass of the component, which implements the accessors over the columns and
/// copies the fields from the row before a system call and back after it. That subclass calls the component's
/// no-argument constructor or, without one, its only non-private constructor with zero-valued arguments (`0`,
/// `false`, `null`); several non-private constructors without a no-argument one, only private constructors, or a
/// constructor declaring checked exceptions are compile errors. What that constructor produces is the component's
/// default value, zeros for an interface; a constructor that throws on those arguments fails engine build with an
/// `IllegalStateException` that names the component, has that exception as its cause and asks for a non-private
/// no-argument constructor.
///
/// A component storing nothing (an empty interface, or a class without stored fields) is a tag: an entity has it or
/// not. A tag has no columns, so systems reach it through a `Store` parameter rather than as a component parameter.
/// Records are not components, so an empty record is not a tag.
///
/// Components are written to snapshots ([World#writeSnapshot(java.io.DataOutput)]) unless marked
/// `@Component(serialized = false)`. A serialized component's members are primitives, `String`, enums or
/// `@EntityRef long`: any other reference field must be `transient`, which leaves it out of snapshots (it takes its
/// default after a load), and an accessor pair, which is always serialized, of any other type is a compile error.
///
/// Both shapes are fully supported, but accessors are the faster choice in hot systems: they read and write the
/// columns directly, while fields are copied around every call. The Milestone 1 spike measured accessors 1.9 to 3.3
/// times faster than fields on aarch64 in the common case (a system updating two small components).
///
/// @since 0.1.0
@Retention(CLASS)
@Target(TYPE)
public @interface Component {

    /// Tells whether snapshots carry the component. When `false`, it is never written, and entities lose it on
    /// load; its members may then be of any type.
    ///
    /// @return `false` to leave the component out of snapshots
    /// @since 0.1.0
    boolean serialized() default true;
}
