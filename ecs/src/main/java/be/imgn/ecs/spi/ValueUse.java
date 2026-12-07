package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

/// A system's use of a provided value, as its generated contribution lists it in [SystemContribution#values()]: a
/// provision, or one consumed parameter. Its kind and type are those the system was compiled against.
///
/// @param host the host class's binary name
/// @param method the system's name, unique in its class
/// @param value the value annotation's binary name
/// @param kind the value's kind, as [ValueDescriptor#kind()]
/// @param type the value type's name, in [ValueDescriptor]'s form
/// @param provides `true` for a provision (the system returns the value), `false` for a consumed parameter
/// @param nullable whether the provider's return, or the consumed parameter, is `@Nullable`
/// @since 0.1.0
public record ValueUse(
        String host, String method, String value, ColumnKind kind, String type, boolean provides, boolean nullable) {

    /// Creates a value use.
    ///
    /// @throws NullPointerException if an argument is `null`
    /// @since 0.1.0
    public ValueUse {
        requireNonNull(host, "host");
        requireNonNull(method, "method");
        requireNonNull(value, "value");
        requireNonNull(kind, "kind");
        requireNonNull(type, "type");
    }
}
