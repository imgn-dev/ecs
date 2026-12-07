package be.imgn.ecs.docs.examples.relationships;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;

@Component
public class Owner {
    @EntityRef
    public long owner;
}
