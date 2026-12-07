package be.imgn.ecs.docs.examples.systems;

import be.imgn.ecs.Interval;

public class Autosave {
    @Interval(5)
    void save() {}
}
