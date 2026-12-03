package be.imgn.ecs.processor;

import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import be.imgn.ecs.processor.SystemParameter.WorldParameter;
import java.util.List;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;

/// A system method, checked.
///
/// @param method the method
/// @param group its group annotation type
/// @param parameters its parameters, in declared order
record SystemModel(ExecutableElement method, TypeElement group, List<SystemParameter> parameters) {

    /// Returns the component parameters, in declared order.
    List<ComponentParameter> components() {
        return parameters.stream()
                .filter(ComponentParameter.class::isInstance)
                .map(ComponentParameter.class::cast)
                .toList();
    }

    /// Returns whether a parameter takes the `World`.
    boolean takesWorld() {
        return parameters.stream().anyMatch(WorldParameter.class::isInstance);
    }
}
