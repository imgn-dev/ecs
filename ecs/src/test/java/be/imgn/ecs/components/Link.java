package be.imgn.ecs.components;

import be.imgn.ecs.EntityRef;

/// The members of the test relationships [Leash], [Bond] and [Grudge]: a target and a weight, the target first in
/// layout order.
public class Link {
    @EntityRef
    public long target;

    public float weight;
}
