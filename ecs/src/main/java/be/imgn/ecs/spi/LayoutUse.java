package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

/// A member's use of a component, as its generated contribution lists it in [SystemContribution#layouts()]: the
/// layout hash of the component the member was compiled against, which engine build compares with the hash of the
/// component on the path before it creates the member.
///
/// @param method the member's name, unique among its host's systems and observers
/// @param component the component's binary name
/// @param layoutHash the component's layout hash at compile time, as [ComponentDescriptor#layoutHash()]
/// @since 0.1.0
public record LayoutUse(String method, String component, long layoutHash) {

    /// Creates a layout use.
    ///
    /// @throws NullPointerException if `method` or `component` is `null`
    /// @since 0.1.0
    public LayoutUse {
        requireNonNull(method, "method");
        requireNonNull(component, "component");
    }
}
