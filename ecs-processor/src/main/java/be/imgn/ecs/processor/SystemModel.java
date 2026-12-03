package be.imgn.ecs.processor;

import be.imgn.ecs.processor.SystemParameter.CommandsParameter;
import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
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
record SystemModel(ExecutableElement method, TypeElement group, List<SystemParameter> parameters, boolean flush) {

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
}
