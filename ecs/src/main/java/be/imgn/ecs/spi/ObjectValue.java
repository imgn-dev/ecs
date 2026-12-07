package be.imgn.ecs.spi;

import org.jspecify.annotations.Nullable;

/// The slot of a provided value of a reference type, owned by the value's generated descriptor: providers store into
/// it, consumers read from it. It holds `null` until the first provision.
///
/// A final class with final accessors, so a provision is one field store and a read one field load. The descriptor
/// knows its exact type argument, so neither the runtime nor generated code needs an unchecked cast.
///
/// @param <T> the value's type
/// @since 0.1.0
public final class ObjectValue<T> {

    private @Nullable T value;

    /// Creates a slot holding `null`.
    ///
    /// @since 0.1.0
    public ObjectValue() {}

    /// Returns the value most recently provided.
    ///
    /// @return the value, or `null` before the first provision or after a provider returned `null`
    /// @since 0.1.0
    public @Nullable T get() {
        return value;
    }

    /// Stores a provided value.
    ///
    /// @param value the value, possibly `null`
    /// @since 0.1.0
    public void set(@Nullable T value) {
        this.value = value;
    }
}
