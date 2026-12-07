package be.imgn.ecs.tests.changes.components;

import be.imgn.ecs.Component;
import org.jspecify.annotations.Nullable;

/// A field class with a member of each kind a comparing write tells apart: a `float` and a `double` by their bits, a
/// reference by identity.
@Component
public class Meter {

    /// The level, compared by its bits.
    public float level;

    /// The total, compared by its bits.
    public double total;

    /// The label, compared by identity; `transient`, since a `Label` is no type snapshots hold.
    public transient @Nullable Label label;
}
