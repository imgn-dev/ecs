package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

import java.util.List;

/// The metadata of a system, reported to the engine by its generated class. Immutable.
///
/// @since 0.1.0
public final class SystemInfo extends MemberInfo {

    private final String group;
    private final List<String> components;

    /// Creates a system's metadata.
    ///
    /// @param host the host class's binary name
    /// @param method the system method's name
    /// @param declarationIndex the method's index among the host's members, in declaration order
    /// @param group the binary name of the system's group annotation
    /// @param components the binary names of the component parameters' types, in parameter order
    /// @throws NullPointerException if an argument, or an element of `components`, is `null`
    /// @throws IllegalArgumentException if `declarationIndex` is negative
    /// @since 0.1.0
    public SystemInfo(String host, String method, int declarationIndex, String group, String... components) {
        super(host, method, declarationIndex);
        this.group = requireNonNull(group, "group");
        this.components = List.of(components);
    }

    /// Returns the binary name of the system's group annotation.
    ///
    /// @return the group annotation's binary name
    /// @since 0.1.0
    public String group() {
        return group;
    }

    /// Returns the binary names of the component parameters' types.
    ///
    /// @return the component types' binary names, in parameter order; unmodifiable
    /// @since 0.1.0
    public List<String> components() {
        return components;
    }
}
