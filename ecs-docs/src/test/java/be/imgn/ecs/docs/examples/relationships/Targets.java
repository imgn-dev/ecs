package be.imgn.ecs.docs.examples.relationships;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import be.imgn.ecs.Relation;

@Component
@Relation
public class Targets {
    @EntityRef
    public long target;

    public float since;
}
