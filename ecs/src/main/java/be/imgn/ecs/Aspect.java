package be.imgn.ecs;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/// The components that select the entities of a [World#query(Aspect)]: required (`with`), excluded (`without`) and
/// alternative (`withAny`, of which an entity needs one), and change filters (`changed`, `added`). Immutable.
///
/// ```java
/// var frozen = world.query(Aspect.with(Frozen.class, Temperature.class));
/// var targets = world.query(Aspect.with(Position.class).without(Dead.class).withAny(Enemy.class, Boss.class));
/// ```
///
/// Each `changed` or `added` call adds one group: an entity passes a group when any of its components changed (or
/// was added) since the query's last pass, and it must pass every group, so `changed(A).changed(B)` requires both
/// and `changed(A, B)` either. A group's components are required, as if given to `with`, and count as a
/// requirement: `Aspect.with().changed(Health.class)` holds the entities whose `Health` changed.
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
    private final List<Set<Class<?>>> changedGroups;
    private final List<Set<Class<?>>> addedGroups;

    private Aspect(Set<Class<?>> required, Set<Class<?>> excluded, Set<Class<?>> alternatives) {
        this(required, excluded, alternatives, List.of(), List.of());
    }

    private Aspect(
            Set<Class<?>> required,
            Set<Class<?>> excluded,
            Set<Class<?>> alternatives,
            List<Set<Class<?>>> changedGroups,
            List<Set<Class<?>>> addedGroups) {
        this.required = required;
        this.excluded = excluded;
        this.alternatives = alternatives;
        this.changedGroups = changedGroups;
        this.addedGroups = addedGroups;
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
        return new Aspect(required, union(excluded, components), alternatives, changedGroups, addedGroups);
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
        return new Aspect(required, excluded, union(alternatives, components), changedGroups, addedGroups);
    }

    /// Returns an aspect that also requires a change: one of these components changed since the query's last pass.
    ///
    /// @param components the components of the group, required too; tags are rejected by [World#query(Aspect)]
    /// @return a new aspect
    /// @throws NullPointerException if `components` or one of its elements is `null`
    /// @throws IllegalArgumentException if `components` is empty
    /// @since 0.1.0
    public Aspect changed(Class<?>... components) {
        checkArgument(components.length > 0, "changed needs at least one component");
        return new Aspect(required, excluded, alternatives, append(changedGroups, components), addedGroups);
    }

    /// Returns an aspect that also requires an addition: one of these components was added since the query's last
    /// pass.
    ///
    /// @param components the components of the group, required too; tags are allowed
    /// @return a new aspect
    /// @throws NullPointerException if `components` or one of its elements is `null`
    /// @throws IllegalArgumentException if `components` is empty
    /// @since 0.1.0
    public Aspect added(Class<?>... components) {
        checkArgument(components.length > 0, "added needs at least one component");
        return new Aspect(required, excluded, alternatives, changedGroups, append(addedGroups, components));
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

    /// Returns the change groups, in call order: an entity must pass each, by a change of one of its components.
    ///
    /// @return the groups; unmodifiable
    /// @since 0.1.0
    public List<Set<Class<?>>> changedGroups() {
        return changedGroups;
    }

    /// Returns the addition groups, in call order: an entity must pass each, by an addition of one of its components.
    ///
    /// @return the groups; unmodifiable
    /// @since 0.1.0
    public List<Set<Class<?>>> addedGroups() {
        return addedGroups;
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof Aspect aspect
                && required.equals(aspect.required)
                && excluded.equals(aspect.excluded)
                && alternatives.equals(aspect.alternatives)
                && changedGroups.equals(aspect.changedGroups)
                && addedGroups.equals(aspect.addedGroups);
    }

    @Override
    public int hashCode() {
        return Objects.hash(required, excluded, alternatives, changedGroups, addedGroups);
    }

    @Override
    public String toString() {
        return "Aspect[with=" + names(required) + ", without=" + names(excluded) + ", withAny=" + names(alternatives)
                + ", changed=" + changedGroups.stream().map(Aspect::names).toList() + ", added="
                + addedGroups.stream().map(Aspect::names).toList() + "]";
    }

    private static Set<Class<?>> union(Set<Class<?>> set, Class<?>[] components) {
        requireNonNull(components, "components");
        var united = new LinkedHashSet<Class<?>>(set);
        for (var component : components) {
            united.add(requireNonNull(component, "components contains null"));
        }
        return Collections.unmodifiableSet(united);
    }

    private static List<Set<Class<?>>> append(List<Set<Class<?>>> groups, Class<?>[] components) {
        var appended = new ArrayList<>(groups);
        appended.add(union(Set.of(), components));
        return List.copyOf(appended);
    }

    private static String names(Set<Class<?>> components) {
        return components.stream().map(Class::getName).toList().toString();
    }
}
