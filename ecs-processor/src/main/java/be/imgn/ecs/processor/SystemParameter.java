package be.imgn.ecs.processor;

import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;

/// A parameter of a system method, by what the generated loop passes to it.
sealed interface SystemParameter {

    /// A component, the entity's, as a `$C$$Impl` placed on its row; for a `@Nullable` one, `null` on the tables
    /// without the component.
    ///
    /// @param component the component type
    /// @param parameter the parameter
    /// @param read whether the parameter is `@Read`, so that the loop does not store its fields back
    /// @param nullable whether the parameter is `@Nullable`, so that the component is optional
    record ComponentParameter(TypeElement component, VariableElement parameter, boolean read, boolean nullable)
            implements SystemParameter {}

    /// The delta given to the tick, `@Delta float`.
    record DeltaParameter() implements SystemParameter {}

    /// The entity handle, `@EntityId long`.
    record EntityIdParameter() implements SystemParameter {}

    /// The `World`.
    record WorldParameter() implements SystemParameter {}

    /// The system's buffer, `Commands`.
    record CommandsParameter() implements SystemParameter {}

    /// A store, `Store<C>`, owned by the system's buffer.
    ///
    /// @param component the component type
    /// @param parameter the parameter
    /// @param read whether the parameter is `@Read`, so that the store is read-only
    record StoreParameter(TypeElement component, VariableElement parameter, boolean read) implements SystemParameter {}

    /// A query, `Query`, over the entities matching the aspect of its annotations.
    ///
    /// @param parameter the parameter
    /// @param aspect its aspect
    record QueryParameter(VariableElement parameter, AspectModel aspect) implements SystemParameter {}

    /// A value, `@V T`, read from its slot once per run.
    ///
    /// @param parameter the parameter
    /// @param value its value annotation
    /// @param nullable whether the parameter is `@Nullable`, so that it may be `null`
    record ValueParameter(VariableElement parameter, ValueModel value, boolean nullable) implements SystemParameter {}
}
