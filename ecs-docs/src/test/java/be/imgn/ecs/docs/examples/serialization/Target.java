package be.imgn.ecs.docs.examples.serialization;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;

@Component
public interface Target {
    @EntityRef
    long entity();

    void entity(long entity);
}
