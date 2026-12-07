package be.imgn.ecs.processor;

import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.CodeBlock;
import java.util.List;
import javax.lang.model.element.TypeElement;
import org.jspecify.annotations.Nullable;

/// A component of this compilation, checked: what its generated classes are made of.
///
/// @param element the component type
/// @param members its stored members, in layout order
/// @param constructorArguments the zero values `$C$$Impl` passes to the component's constructor, in order
/// @param layout the layout constant
/// @param relation the relationship a `@Relation` component is, or `null` for any other component
record ComponentModel(
        TypeElement element,
        List<Member> members,
        List<CodeBlock> constructorArguments,
        String layout,
        @Nullable Relation relation) {

    /// Returns the name of the component type.
    ClassName type() {
        return ClassName.of(element);
    }

    /// Returns the name of its implementation, `$C$$Impl`.
    ClassName impl() {
        return type().generatedName("Impl");
    }

    /// Returns the name of its descriptor, `$C$$Component`.
    ClassName descriptor() {
        return type().generatedName("Component");
    }

    /// Returns the name of its store, `$C$$Store`.
    ClassName store() {
        return type().generatedName("Store");
    }

    /// Returns whether the component has fields, which systems load before each call and store after it.
    boolean hasFields() {
        return members.stream().anyMatch(FieldMember.class::isInstance);
    }

    /// Returns whether the component has accessor pairs, whose setters write their cells directly.
    boolean hasAccessors() {
        return members.stream().anyMatch(AccessorMember.class::isInstance);
    }

    /// Returns whether the component is a tag: it stores no member, so it has no columns.
    boolean isTag() {
        return members.isEmpty();
    }

    /// Returns whether a member of the component holds an entity handle.
    boolean hasEntityRefs() {
        return members.stream().anyMatch(Member::entityRef);
    }

    /// Returns whether a member is the target of the relationship the component is, which the runtime alone writes once
    /// the relationship is on an entity.
    boolean isTarget(Member member) {
        return relation != null && relation.target() == member.index();
    }

    /// The relationship a `@Relation` component is.
    ///
    /// @param target the layout index of its target, its one `@EntityRef` member, a `long` field
    /// @param onTargetDestroyed the name of its `OnTargetDestroyed` constant, such as `REMOVE`
    record Relation(int target, String onTargetDestroyed) {}
}
