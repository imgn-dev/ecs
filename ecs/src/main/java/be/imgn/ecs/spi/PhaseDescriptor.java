package be.imgn.ecs.spi;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import java.util.List;

/// The descriptor of a phase, generated as `$Phase$$Phase` beside every annotation type marked
/// `@PhaseAnnotation` and contributed to `Set<PhaseDescriptor>`. Immutable.
///
/// The engine reads it once, when it is built: a phase is known to the engine when its descriptor is present.
///
/// @since 0.1.0
public abstract class PhaseDescriptor {

    private final String phase;
    private final String group;
    private final List<String> before;
    private final List<String> after;

    /// Creates a phase descriptor.
    ///
    /// @param phase the phase annotation's binary name
    /// @param group the binary name of its group annotation
    /// @param before the binary names of the phases (or the group, for its main phase) this one runs before
    /// @param after the binary names of the phases (or the group, for its main phase) this one runs after
    /// @throws NullPointerException if an argument, or an element of a list, is `null`
    /// @throws IllegalArgumentException if `before` and `after` are both empty
    /// @since 0.1.0
    protected PhaseDescriptor(String phase, String group, List<String> before, List<String> after) {
        this.phase = requireNonNull(phase, "phase");
        this.group = requireNonNull(group, "group");
        this.before = List.copyOf(before);
        this.after = List.copyOf(after);
        checkArgument(
                !this.before.isEmpty() || !this.after.isEmpty(),
                "Phase %s orders itself before or after nothing",
                phase);
    }

    /// Returns the phase annotation's binary name.
    ///
    /// @return the phase's binary name
    /// @since 0.1.0
    public final String phase() {
        return phase;
    }

    /// Returns the binary name of the phase's group annotation.
    ///
    /// @return the group's binary name
    /// @since 0.1.0
    public final String group() {
        return group;
    }

    /// Returns the phases this one runs before.
    ///
    /// @return binary names of phases, or of the group for its main phase; unmodifiable
    /// @since 0.1.0
    public final List<String> before() {
        return before;
    }

    /// Returns the phases this one runs after.
    ///
    /// @return binary names of phases, or of the group for its main phase; unmodifiable
    /// @since 0.1.0
    public final List<String> after() {
        return after;
    }

    @Override
    public String toString() {
        return "PhaseDescriptor[" + phase + " of " + group + ", before " + before + ", after " + after + "]";
    }
}
