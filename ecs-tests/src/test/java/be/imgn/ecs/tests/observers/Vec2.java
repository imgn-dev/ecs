package be.imgn.ecs.tests.observers;

/// A point in the plane: a provided value's type, not a component.
public final class Vec2 {

    private float x;
    private float y;

    /// Creates the origin.
    public Vec2() {}

    /// Returns the abscissa.
    ///
    /// @return the abscissa
    public float x() {
        return x;
    }

    /// Returns the ordinate.
    ///
    /// @return the ordinate
    public float y() {
        return y;
    }

    /// Moves the point.
    ///
    /// @param x the abscissa
    /// @param y the ordinate
    public void set(float x, float y) {
        this.x = x;
        this.y = y;
    }
}
