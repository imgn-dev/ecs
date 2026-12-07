package be.imgn.ecs.spi;

/// The slot of a provided value of type `boolean`, owned by the value's generated descriptor: providers store into it,
/// consumers read from it. It holds `false` until the first provision.
///
/// A final class with final accessors, so a provision is one field store and a read one field load.
///
/// @since 0.1.0
public final class BooleanValue {

    private boolean value;

    /// Creates a slot holding `false`.
    ///
    /// @since 0.1.0
    public BooleanValue() {}

    /// Returns the value most recently provided.
    ///
    /// @return the value, or `false` before the first provision
    /// @since 0.1.0
    public boolean get() {
        return value;
    }

    /// Stores a provided value.
    ///
    /// @param value the value
    /// @since 0.1.0
    public void set(boolean value) {
        this.value = value;
    }
}
