package be.imgn.ecs.tests.values;

import be.imgn.ecs.tests.components.Position;

/// A camera centred on a point, seeing every position within its range: the type of a reference value.
///
/// @param x the abscissa of its centre
/// @param y the ordinate of its centre
/// @param range how far it sees, along each axis
public record Camera(float x, float y, float range) {

    /// Returns whether the camera sees a position.
    ///
    /// @param position the position
    /// @return whether it lies within range of the centre, along both axes
    public boolean sees(Position position) {
        return Math.abs(position.x() - x) <= range && Math.abs(position.y() - y) <= range;
    }
}
