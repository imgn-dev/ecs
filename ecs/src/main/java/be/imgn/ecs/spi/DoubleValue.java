package be.imgn.ecs.spi;

/// The slot of a provided value of type `double`, owned by the value's generated descriptor: providers store into it,
/// consumers read from it. It holds `0` until the first provision.
///
/// A final class with final accessors, so a provision is one field store and a read one field load.
///
/// @since 0.1.0
public final class DoubleValue {

    private double value;

    /// Creates a slot holding `0`.
    ///
    /// @since 0.1.0
    public DoubleValue() {}

    /// Returns the value most recently provided.
    ///
    /// @return the value, or `0` before the first provision
    /// @since 0.1.0
    public double get() {
        return value;
    }

    /// Stores a provided value.
    ///
    /// @param value the value
    /// @since 0.1.0
    public void set(double value) {
        this.value = value;
    }
}
