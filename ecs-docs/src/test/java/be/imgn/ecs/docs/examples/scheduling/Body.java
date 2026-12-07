package be.imgn.ecs.docs.examples.scheduling;

import be.imgn.ecs.Component;

@Component
public interface Body {
    int value();

    void value(int value);
}
