package be.imgn.ecs.docs.examples.relationships;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import be.imgn.ecs.Relation;

@Component
@Relation
public interface Follows {
    @EntityRef
    long leader();

    void leader(long leader);
}
