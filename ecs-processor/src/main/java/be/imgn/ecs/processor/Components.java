package be.imgn.ecs.processor;

import be.imgn.gaia.processing.source.ClassName;
import java.util.HashMap;
import java.util.Map;
import javax.lang.model.element.TypeElement;
import org.jspecify.annotations.Nullable;

/// The components of this compilation that the component step has processed, across rounds, by qualified name: so
/// that a host never looks for a descriptor that is not written yet, and never reports a second error for a
/// component that has one.
final class Components {

    private final Map<String, Outcome> outcomes = new HashMap<>();

    /// Records a component whose classes are generated.
    void generated(ComponentModel model) {
        outcomes.put(
                model.element().getQualifiedName().toString(),
                new Generated(
                        model.impl(), model.hasFields(), model.hasAccessors(), model.isTag(), model.layoutHash()));
    }

    /// Records a component that has errors.
    void failed(TypeElement component) {
        outcomes.put(component.getQualifiedName().toString(), new Failed());
    }

    /// Returns what became of a component of this compilation, or `null` if it is not processed yet.
    @Nullable
    Outcome outcome(TypeElement component) {
        return outcomes.get(component.getQualifiedName().toString());
    }

    /// What became of a component of this compilation.
    sealed interface Outcome permits Generated, Failed {}

    /// A component whose classes are generated, its `$C$$Store` included.
    ///
    /// @param impl the name of its `$C$$Impl`
    /// @param hasFields whether it has fields
    /// @param hasAccessors whether it has accessor pairs
    /// @param tag whether it is a tag, with no stored member
    /// @param layoutHash its layout hash, which its users record
    record Generated(ClassName impl, boolean hasFields, boolean hasAccessors, boolean tag, long layoutHash)
            implements Outcome {}

    /// A component that has errors, already reported.
    record Failed() implements Outcome {}
}
