package be.imgn.ecs.docs.examples.relationships;

import be.imgn.ecs.Component;

@Component
public interface Squad {
    int members();

    void members(int members);
}
