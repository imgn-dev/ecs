package be.imgn.ecs.docs.examples.providedvalues;

import be.imgn.ecs.Read;
import org.jspecify.annotations.Nullable;

public class Culling {
    @Frame
    void cull(Sprite sprite, @Read Position position, @ActiveCamera @Nullable Camera camera) {
        sprite.visible(camera != null && Math.abs(position.x() - camera.x()) <= camera.halfWidth());
    }
}
