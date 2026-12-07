package be.imgn.ecs.tests.relations.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import be.imgn.ecs.Relation;

/// A relationship with accessor data, filtered on by a `@Changed` system, so its tables track it.
@Component
@Relation
public abstract class Tether {

    /// The anchor.
    @EntityRef
    public long anchor;

    /// The length.
    public float length;

    /// Returns the slack.
    ///
    /// @return the slack
    public abstract float slack();

    /// Sets the slack.
    ///
    /// @param slack the slack
    public abstract void slack(float slack);
}
