package be.imgn.ecs.docs.examples.systems;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Interval;

public class Clock {
    private int frames;
    private float saved;

    @Physics
    void count() {
        frames++;
    }

    @Physics
    @Interval(1)
    void autosave(@Delta float delta) {
        saved += delta;
    }

    int frames() {
        return frames;
    }

    float saved() {
        return saved;
    }
}
