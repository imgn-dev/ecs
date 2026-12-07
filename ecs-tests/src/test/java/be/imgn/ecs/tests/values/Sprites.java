package be.imgn.ecs.tests.values;

import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Previous;
import be.imgn.ecs.tests.components.Sprite;

/// The vision's consumer of the render alpha: it picks a sprite's frame from how far its entity has moved between the
/// previous position and the current one, at that alpha.
public final class Sprites {

    @Frame
    void place(Sprite sprite, @Read Position position, @Read Previous previous, @RenderAlpha float alpha) {
        var x = previous.x + (position.x() - previous.x) * alpha;
        sprite.frame = Math.round(x);
    }
}
