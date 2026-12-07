package be.imgn.ecs.tests.snapshots.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import be.imgn.ecs.Relation;

/// A relationship left out of snapshots.
@Component(serialized = false)
@Relation
public class Shadow {
    /// The target's handle.
    @EntityRef
    public long target;
}
