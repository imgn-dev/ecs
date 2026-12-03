package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// A drawable sprite: a plain class with public fields and defaults from their initializers.
@Component
public class Sprite {

    /// The layer the sprite is drawn on.
    public Layer layer = Layer.WORLD;

    /// The sprite's name.
    public String name = "";

    /// The animation frame.
    public int frame;

    /// Whether the sprite is drawn.
    public boolean visible = true;
}
