package be.imgn.ecs.processor;

import be.imgn.ecs.processor.SystemParameter.CommandsParameter;
import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import be.imgn.ecs.processor.SystemParameter.QueryParameter;
import be.imgn.ecs.processor.SystemParameter.StoreParameter;
import be.imgn.ecs.processor.SystemParameter.WorldParameter;
import java.util.List;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;

/// A system method, checked.
///
/// @param method the method
/// @param group its group annotation type
/// @param parameters its parameters, in declared order
/// @param flush whether the method is `@Flush`
/// @param aspect its aspect: the non-null component parameters and the aspect annotations of the method
record SystemModel(
        ExecutableElement method,
        TypeElement group,
        List<SystemParameter> parameters,
        boolean flush,
        AspectModel aspect) {

    /// Returns the component parameters, in declared order.
    List<ComponentParameter> components() {
        return parameters.stream()
                .filter(ComponentParameter.class::isInstance)
                .map(ComponentParameter.class::cast)
                .toList();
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
}
