package be.imgn.ecs.tests.templates.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Relation;

/// A relationship dropped from its source when its target is destroyed.
@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.REMOVE)
public class Leash {

    /// The target's handle.
    @EntityRef
    public long target;
}
