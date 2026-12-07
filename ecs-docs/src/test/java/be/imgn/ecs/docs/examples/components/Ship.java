package be.imgn.ecs.docs.examples.components;

import be.imgn.ecs.Component;

@Component
public abstract class Ship {
    public String name = "unnamed";

    public abstract float hull();

    public abstract void hull(float hull);
}
