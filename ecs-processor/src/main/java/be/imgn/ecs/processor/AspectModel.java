package be.imgn.ecs.processor;

import java.util.List;
import javax.lang.model.element.TypeElement;

/// An aspect: the components an entity must have, must not have, and must have one of.
///
/// @param all the required components, without duplicates
/// @param none the excluded components, without duplicates
/// @param any the alternatives, one of which is required when there are any, without duplicates
record AspectModel(List<TypeElement> all, List<TypeElement> none, List<TypeElement> any) {

    /// Returns whether the aspect requires a component, through `all` or `any`: without a requirement, it matches
    /// every entity.
    boolean hasRequirement() {
        return !all.isEmpty() || !any.isEmpty();
    }
}
