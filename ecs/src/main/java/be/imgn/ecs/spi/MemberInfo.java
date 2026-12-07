package be.imgn.ecs.spi;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

/// The common metadata of a host's members, its systems and its observers: their host, name and declaration index.
/// Immutable.
///
/// @since 0.1.0
public abstract sealed class MemberInfo permits SystemInfo, ObserverInfo {

    private final String host;
    private final String method;
    private final int declarationIndex;

    MemberInfo(String host, String method, int declarationIndex) {
        this.host = requireNonNull(host, "host");
        this.method = requireNonNull(method, "method");
        checkArgument(declarationIndex >= 0, "declarationIndex must not be negative");
        this.declarationIndex = declarationIndex;
    }

    /// Returns the host class's binary name.
    ///
    /// @return the binary name of the class declaring the member
    /// @since 0.1.0
    public final String host() {
        return host;
    }

    /// Returns the member's method name.
    ///
    /// @return the method name
    /// @since 0.1.0
    public final String method() {
        return method;
    }

    /// Returns the member's index among the host's members, in declaration order.
    ///
    /// @return the declaration index, from 0
    /// @since 0.1.0
    public final int declarationIndex() {
        return declarationIndex;
    }
}
