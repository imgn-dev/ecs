package be.imgn.ecs.tests.values;

import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Sprite;
import org.jspecify.annotations.Nullable;

/// The vision's consumer of the active camera, in another group than its standalone provider.
public final class Culling {

    @Frame
    void cull(Sprite sprite, @Read Position position, @ActiveCamera @Nullable Camera camera) {
        sprite.visible = camera != null && camera.sees(position);
    }
}
