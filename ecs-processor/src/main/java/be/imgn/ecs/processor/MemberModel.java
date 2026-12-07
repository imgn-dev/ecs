package be.imgn.ecs.processor;

import be.imgn.ecs.processor.SystemParameter.CommandsParameter;
import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import be.imgn.ecs.processor.SystemParameter.EntityIdParameter;
import be.imgn.ecs.processor.SystemParameter.QueryParameter;
import be.imgn.ecs.processor.SystemParameter.StoreParameter;
import be.imgn.ecs.processor.SystemParameter.ValueParameter;
import be.imgn.ecs.processor.SystemParameter.WorldParameter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import org.jspecify.annotations.Nullable;

/// A member of a host, checked: a system or an observer. Both take the same parameters, but `@Delta` for an observer,
/// and have an aspect.
sealed interface MemberModel permits SystemModel, ObserverModel {

    /// Returns the method.
    ExecutableElement method();

    /// Returns the parameters, in declared order.
    List<SystemParameter> parameters();

    /// Returns the aspect: the components the entities must have, must not have and must have one of, with the change
    /// filters.
    AspectModel aspect();

    /// Returns the value the member provides, or `null`: only a system provides one.
    default SystemModel.@Nullable Provision provision() {
        return null;
    }

    /// Returns the component parameters, in declared order.
    default List<ComponentParameter> components() {
        return parameters().stream()
                .filter(ComponentParameter.class::isInstance)
                .map(ComponentParameter.class::cast)
                .toList();
    }

    /// Returns the component parameters the member writes: those that are not `@Read`, in declared order.
    default List<ComponentParameter> written() {
        return components().stream().filter(parameter -> !parameter.read()).toList();
    }

    /// Returns the components the method's change filters name that are not component parameters, `@Changed` first,
    /// without duplicates: the member needs their ids for the stamp tests.
    default List<TypeElement> filterOnly() {
        var taken = components().stream().map(ComponentParameter::component).toList();
        return Stream.concat(aspect().changed().stream(), aspect().added().stream())
                .distinct()
                .filter(component -> !taken.contains(component))
                .toList();
    }

    /// Returns whether the member takes a start, `begin()`, on each run: it writes a component parameter or a
    /// writable store, or it filters by change, on the method or on a `Query` parameter. Its start is observed by
    /// nothing otherwise.
    default boolean begins() {
        return !written().isEmpty() || stores().stream().anyMatch(store -> !store.read()) || windowed();
    }

    /// Returns whether a run reads the member's last start, for a change filter on the method or on a `Query`
    /// parameter.
    default boolean windowed() {
        return aspect().filtered()
                || queries().stream().anyMatch(query -> query.aspect().filtered());
    }

    /// Returns every component the member uses, in first-use order and without duplicates: its component
    /// parameters, `@Nullable` ones included, its aspect and change filters, its stores, its queries' aspects
    /// and change filters, and the component an observer observes. Engine build checks the layout of each
    /// against the one the member was compiled against.
    default List<TypeElement> usedComponents() {
        var used = new LinkedHashSet<TypeElement>();
        components().forEach(parameter -> used.add(parameter.component()));
        addAspect(used, aspect());
        stores().forEach(store -> used.add(store.component()));
        queries().forEach(query -> addAspect(used, query.aspect()));
        var observed = this instanceof ObserverModel observer ? observer.observed() : null;
        if (observed != null) {
            used.add(observed);
        }
        return List.copyOf(used);
    }

    private static void addAspect(Set<TypeElement> used, AspectModel aspect) {
        used.addAll(aspect.all());
        used.addAll(aspect.none());
        used.addAll(aspect.any());
        used.addAll(aspect.changed());
        used.addAll(aspect.added());
    }

    /// Returns the store parameters, in declared order.
    default List<StoreParameter> stores() {
        return parameters().stream()
                .filter(StoreParameter.class::isInstance)
                .map(StoreParameter.class::cast)
                .toList();
    }

    /// Returns the query parameters, in declared order.
    default List<QueryParameter> queries() {
        return parameters().stream()
                .filter(QueryParameter.class::isInstance)
                .map(QueryParameter.class::cast)
                .toList();
    }

    /// Returns the value parameters, in declared order.
    default List<ValueParameter> values() {
        return parameters().stream()
                .filter(ValueParameter.class::isInstance)
                .map(ValueParameter.class::cast)
                .toList();
    }

    /// Returns whether a parameter takes the entity handle.
    default boolean takesEntityId() {
        return parameters().stream().anyMatch(EntityIdParameter.class::isInstance);
    }

    /// Returns whether a parameter takes the `World`.
    default boolean takesWorld() {
        return parameters().stream().anyMatch(WorldParameter.class::isInstance);
    }

    /// Returns whether a parameter takes the member's `Commands`.
    default boolean takesCommands() {
        return parameters().stream().anyMatch(CommandsParameter.class::isInstance);
    }

    /// Returns whether the member has a buffer: it takes `Commands` or a store, which the buffer owns.
    default boolean buffered() {
        return takesCommands() || !stores().isEmpty();
    }
}
