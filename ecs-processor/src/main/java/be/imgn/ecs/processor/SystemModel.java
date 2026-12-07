package be.imgn.ecs.processor;

import be.imgn.ecs.processor.SystemParameter.CommandsParameter;
import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import be.imgn.ecs.processor.SystemParameter.QueryParameter;
import be.imgn.ecs.processor.SystemParameter.StoreParameter;
import be.imgn.ecs.processor.SystemParameter.ValueParameter;
import be.imgn.ecs.processor.SystemParameter.WorldParameter;
import java.util.List;
import java.util.stream.Stream;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import org.jspecify.annotations.Nullable;

/// A system method, checked.
///
/// @param method the method
/// @param group its group annotation type, or `null` for a standalone system
/// @param phase its phase annotation type, the group for the group's main phase, or `null` for a standalone system
/// @param parameters its parameters, in declared order
/// @param flush whether the method is `@Flush`
/// @param aspect its aspect: the non-null component parameters, the aspect annotations and the change filters of the
/// method
/// @param interval its `@Interval` amount, or 0 without one
/// @param constraints its ordering constraints, `@Before` first, then `@After`, each in the order written
/// @param provision the value it provides, or `null` if it provides none
record SystemModel(
        ExecutableElement method,
        @Nullable TypeElement group,
        @Nullable TypeElement phase,
        List<SystemParameter> parameters,
        boolean flush,
        AspectModel aspect,
        float interval,
        List<ConstraintModel> constraints,
        @Nullable Provision provision) {

    /// Returns whether the system is `@Standalone`: in no group, run only when ticked through its handle.
    boolean standalone() {
        return group == null;
    }

    /// Returns whether the system runs once per tick rather than per entity: it has no non-null component parameter
    /// and its aspect requires nothing.
    boolean noEntity() {
        return !aspect.hasRequirement();
    }

    /// Returns the component parameters, in declared order.
    List<ComponentParameter> components() {
        return parameters.stream()
                .filter(ComponentParameter.class::isInstance)
                .map(ComponentParameter.class::cast)
                .toList();
    }

    /// Returns the component parameters the system writes: those that are not `@Read`, in declared order.
    List<ComponentParameter> written() {
        return components().stream().filter(parameter -> !parameter.read()).toList();
    }

    /// Returns the components the method's change filters name that are not component parameters, `@Changed` first,
    /// without duplicates: the system needs their ids for the stamp tests.
    List<TypeElement> filterOnly() {
        var taken = components().stream().map(ComponentParameter::component).toList();
        return Stream.concat(aspect.changed().stream(), aspect.added().stream())
                .distinct()
                .filter(component -> !taken.contains(component))
                .toList();
    }

    /// Returns whether the system takes a start, `begin()`, on each run: it writes a component parameter or a
    /// writable store, or it filters by change, on the method or on a `Query` parameter. Its start is observed by
    /// nothing otherwise.
    boolean begins() {
        return !written().isEmpty()
                || stores().stream().anyMatch(store -> !store.read())
                || aspect.filtered()
                || queries().stream().anyMatch(query -> query.aspect().filtered());
    }

    /// Returns the store parameters, in declared order.
    List<StoreParameter> stores() {
        return parameters.stream()
                .filter(StoreParameter.class::isInstance)
                .map(StoreParameter.class::cast)
                .toList();
    }

    /// Returns the query parameters, in declared order.
    List<QueryParameter> queries() {
        return parameters.stream()
                .filter(QueryParameter.class::isInstance)
                .map(QueryParameter.class::cast)
                .toList();
    }

    /// Returns the value parameters, in declared order.
    List<ValueParameter> values() {
        return parameters.stream()
                .filter(ValueParameter.class::isInstance)
                .map(ValueParameter.class::cast)
                .toList();
    }

    /// Returns whether a parameter takes the `World`.
    boolean takesWorld() {
        return parameters.stream().anyMatch(WorldParameter.class::isInstance);
    }

    /// Returns whether a parameter takes the system's `Commands`.
    boolean takesCommands() {
        return parameters.stream().anyMatch(CommandsParameter.class::isInstance);
    }

    /// Returns whether the system has a buffer: it takes `Commands` or a store, which the buffer owns.
    boolean buffered() {
        return takesCommands() || !stores().isEmpty();
    }

    /// Returns whether the aspect is that of the component parameters alone: every one non-null, and no aspect
    /// annotation adding to it.
    boolean plainAspect() {
        var components = components();
        return components.stream().noneMatch(ComponentParameter::nullable)
                && aspect.all().size() == components.size()
                && aspect.none().isEmpty()
                && aspect.any().isEmpty();
    }

    /// A value a system provides: its run stores the method's return value into the value's slot.
    ///
    /// @param value the value annotation
    /// @param nullable whether the method's return type is `@Nullable`
    record Provision(ValueModel value, boolean nullable) {}
}
