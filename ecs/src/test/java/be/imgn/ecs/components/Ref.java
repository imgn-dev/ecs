package be.imgn.ecs.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;

/// A test component with a plain entity reference: checked and remapped, never indexed.
@Component
public class Ref {
    @EntityRef
    public long owner;

    public int tag;
}
