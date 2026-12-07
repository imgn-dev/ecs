package be.imgn.ecs.docs.examples.providedvalues;

import be.imgn.ecs.Read;

public class Sprites {
    @Frame
    void place(Sprite sprite, @Read Position position, @Read Previous previous, @RenderAlpha float alpha) {
        sprite.x(previous.x() + (position.x() - previous.x()) * alpha);
    }
}
