package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A position at the previous update, in the field shape.
@Component
public class PreviousFields {
    /// The abscissa.
    public float x;

    /// The ordinate.
    public float y;
}
