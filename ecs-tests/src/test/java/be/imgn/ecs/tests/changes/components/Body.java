package be.imgn.ecs.tests.changes.components;

import be.imgn.ecs.Component;

/// A body in the broadphase: a data component, so the broadphase reads its radius.
@Component
public class Body {

    /// The radius of the body.
    public float radius;
}
