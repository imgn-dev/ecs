package be.imgn.ecs.processor;

import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import java.util.List;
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
/// @param access what it reads and writes, and whether it is `@Parallel`
record SystemModel(
        ExecutableElement method,
        @Nullable TypeElement group,
        @Nullable TypeElement phase,
        List<SystemParameter> parameters,
        boolean flush,
        AspectModel aspect,
        float interval,
        List<ConstraintModel> constraints,
        @Nullable Provision provision,
        AccessModel access)
        implements MemberModel {

    /// Returns whether the system is `@Standalone`: in no group, run only when ticked through its handle.
    boolean standalone() {
        return group == null;
    }

    /// Returns whether the system runs once per tick rather than per entity: it has no non-null component parameter
    /// and its aspect requires nothing.
    boolean noEntity() {
        return !aspect.hasRequirement();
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
