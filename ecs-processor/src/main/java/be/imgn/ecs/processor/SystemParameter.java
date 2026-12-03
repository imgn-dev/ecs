package be.imgn.ecs.processor;

import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;

/// A parameter of a system method, by what the generated loop passes to it.
sealed interface SystemParameter {

    /// A component, the entity's, as a `$C$$Impl` placed on its row.
    ///
    /// @param component the component type
    /// @param parameter the parameter
    /// @param read whether the parameter is `@Read`, so that the loop does not store its fields back
    record ComponentParameter(TypeElement component, VariableElement parameter, boolean read)
            implements SystemParameter {}

    /// The delta given to the tick, `@Delta float`.
    record DeltaParameter() implements SystemParameter {}

    /// The entity handle, `@EntityId long`.
    record EntityIdParameter() implements SystemParameter {}

    /// The `World`.
    record WorldParameter() implements SystemParameter {}
}
