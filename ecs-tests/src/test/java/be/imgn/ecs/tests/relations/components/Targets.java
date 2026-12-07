package be.imgn.ecs.tests.relations.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import be.imgn.ecs.Relation;

/// A hunter's prey, with data next to its target: losing the target removes it from the hunter.
@Component
@Relation
public class Targets {

    /// The prey.
    @EntityRef
    public long target;

    /// How long the lock has held.
    public float lockedFor;
}
