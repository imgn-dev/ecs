package be.imgn.ecs.tests.relations.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Relation;

/// A relationship with accessor data that no system filters on, so its tables do not track it.
@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.NONE)
public abstract class Clasp {

    /// The hook.
    @EntityRef
    public long hook;

    /// The strength.
    public int strength;

    /// Returns the grip.
    ///
    /// @return the grip
    public abstract int grip();

    /// Sets the grip.
    ///
    /// @param grip the grip
    public abstract void grip(int grip);
}
