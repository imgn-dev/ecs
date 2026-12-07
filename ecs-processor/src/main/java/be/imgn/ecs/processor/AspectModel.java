package be.imgn.ecs.processor;

import java.util.List;
import javax.lang.model.element.TypeElement;

/// An aspect: the components an entity must have, must not have, and must have one of; and its change filters, whose
/// components `all` holds too (`@Changed` and `@Added` imply `@With`).
///
/// @param all the required components, without duplicates
/// @param none the excluded components, without duplicates
/// @param any the alternatives, one of which is required when there are any, without duplicates
/// @param changed the components of `@Changed`, one of which changed for an entity to pass, without duplicates
/// @param added the components of `@Added`, one of which was added for an entity to pass, without duplicates
record AspectModel(
        List<TypeElement> all,
        List<TypeElement> none,
        List<TypeElement> any,
        List<TypeElement> changed,
        List<TypeElement> added) {

    /// Returns whether the aspect requires a component, through `all` or `any`: without a requirement, it matches
    /// every entity.
    boolean hasRequirement() {
        return !all.isEmpty() || !any.isEmpty();
    }

    /// Returns whether the aspect filters by change, through `@Changed` or `@Added`.
    boolean filtered() {
        return !changed.isEmpty() || !added.isEmpty();
    }
}
