package be.imgn.ecs.tests.relations.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Relation;

/// A relationship that keeps the dead attacker's handle: `isAlive` tells.
@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.NONE)
public class LastAttacker {

    /// The attacker.
    @EntityRef
    public long attacker;
}
