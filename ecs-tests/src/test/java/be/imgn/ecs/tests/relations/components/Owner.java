package be.imgn.ecs.tests.relations.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;

/// A plain reference: checked and remapped, never indexed, no policy.
@Component
public class Owner {

    /// The owner.
    @EntityRef
    public long owner;
}
