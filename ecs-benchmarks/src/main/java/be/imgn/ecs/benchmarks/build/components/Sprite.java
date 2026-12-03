package be.imgn.ecs.benchmarks.build.components;

import be.imgn.ecs.Component;

/// A sprite, in the field shape: an enum, a `String`, an `int` and a `boolean`, with defaults.
@Component
public class Sprite {
    /// The layer.
    public Layer layer = Layer.WORLD;

    /// The name.
    public String name = "";

    /// The animation frame.
    public int frame;

    /// Whether the sprite is drawn.
    public boolean visible = true;
}
