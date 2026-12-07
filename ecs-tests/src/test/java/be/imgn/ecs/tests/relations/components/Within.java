package be.imgn.ecs.tests.relations.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Relation;

/// A second relationship that destroys its sources, with a higher id than `ChildOf` (ids follow binary names), so a
/// target with both kinds of sources shows the policies applied in id order.
@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.DESTROY_SOURCE)
public class Within {

    /// The zone.
    @EntityRef
    public long zone;
}
