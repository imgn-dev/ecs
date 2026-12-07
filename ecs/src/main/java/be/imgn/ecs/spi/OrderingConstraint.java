package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

/// An ordering constraint of a system, from one `@Before` or `@After` annotation.
///
/// @param before `true` for `@Before`: the constrained system runs before the target; `false` for `@After`
/// @param host the target class's binary name
/// @param method the target system's name; `""` for every system of `host` in the constrained system's group and
/// phase
/// @since 0.1.0
public record OrderingConstraint(boolean before, String host, String method) {

    /// Creates a constraint.
    ///
    /// @throws NullPointerException if `host` or `method` is `null`
    /// @since 0.1.0
    public OrderingConstraint {
        requireNonNull(host, "host");
        requireNonNull(method, "method");
    }
}
