package be.imgn.ecs.tests.snapshots.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Relation;

/// A relationship left as it is when its target is destroyed.
@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.NONE)
public class Anchor {
    /// The target's handle.
    @EntityRef
    public long target;
}
