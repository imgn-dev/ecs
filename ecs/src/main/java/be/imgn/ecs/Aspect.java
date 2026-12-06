package be.imgn.ecs;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/// The components that select the entities of a [World#query(Aspect)]: required (`with`), excluded (`without`) and
/// alternative (`withAny`, of which an entity needs one). Immutable.
///
/// ```java
/// var frozen = world.query(Aspect.with(Frozen.class, Temperature.class));
/// var targets = world.query(Aspect.with(Position.class).without(Dead.class).withAny(Enemy.class, Boss.class));
/// ```
///
/// Each call returns a new aspect whose sets are the union of this one's and the arguments, so argument order and
/// duplicates do not matter: two aspects are equal when their three sets are. Whether the classes are components of
/// a world, and whether the aspect can match anything, is checked by [World#query(Aspect)].
///
/// @since 0.1.0
public final class Aspect {

    private final Set<Class<?>> required;
    private final Set<Class<?>> excluded;
    private final Set<Class<?>> alternatives;

    private Aspect(Set<Class<?>> required, Set<Class<?>> excluded, Set<Class<?>> alternatives) {
        this.required = required;
        this.excluded = excluded;
        this.alternatives = alternatives;
    }

    /// Returns an aspect requiring components.
    ///
    /// @param components the required component types; may be empty when [#withAny(Class...)] follows
    /// @return the aspect
    /// @throws NullPointerException if `components` or one of its elements is `null`
    /// @since 0.1.0
    public static Aspect with(Class<?>... components) {
        return new Aspect(union(Set.of(), components), Set.of(), Set.of());
    }

    /// Returns an aspect that also excludes components.
    ///
    /// @param components the excluded component types
    /// @return a new aspect
    /// @throws NullPointerException if `components` or one of its elements is `null`
    /// @throws IllegalArgumentException if `components` is empty
    /// @since 0.1.0
    public Aspect without(Class<?>... components) {
        checkArgument(components.length > 0, "without needs at least one component");
        return new Aspect(required, union(excluded, components), alternatives);
    }

    /// Returns an aspect that also accepts these alternatives, of which an entity needs one.
    ///
    /// @param components the alternative component types
    /// @return a new aspect
    /// @throws NullPointerException if `components` or one of its elements is `null`
    /// @throws IllegalArgumentException if `components` is empty
    /// @since 0.1.0
    public Aspect withAny(Class<?>... components) {
        checkArgument(components.length > 0, "withAny needs at least one component");
        return new Aspect(required, excluded, union(alternatives, components));
    }

    /// Returns the required components.
    ///
    /// @return the required component types; unmodifiable
    /// @since 0.1.0
    public Set<Class<?>> required() {
        return required;
    }

    /// Returns the excluded components.
    ///
    /// @return the excluded component types; unmodifiable
    /// @since 0.1.0
    public Set<Class<?>> excluded() {
        return excluded;
    }

    /// Returns the alternatives, of which an entity needs one when there are any.
    ///
    /// @return the alternative component types; unmodifiable
    /// @since 0.1.0
    public Set<Class<?>> alternatives() {
        return alternatives;
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof Aspect aspect
                && required.equals(aspect.required)
                && excluded.equals(aspect.excluded)
                && alternatives.equals(aspect.alternatives);
    }

    @Override
    public int hashCode() {
        return (31 * required.hashCode() + excluded.hashCode()) * 31 + alternatives.hashCode();
    }

    @Override
    public String toString() {
        return "Aspect[with=" + names(required) + ", without=" + names(excluded) + ", withAny=" + names(alternatives)
                + "]";
    }

    private static Set<Class<?>> union(Set<Class<?>> set, Class<?>[] components) {
        requireNonNull(components, "components");
        var united = new LinkedHashSet<Class<?>>(set);
        for (var component : components) {
            united.add(requireNonNull(component, "components contains null"));
        }
        return Collections.unmodifiableSet(united);
    }

    private static String names(Set<Class<?>> components) {
        return components.stream().map(Class::getName).toList().toString();
    }
}
