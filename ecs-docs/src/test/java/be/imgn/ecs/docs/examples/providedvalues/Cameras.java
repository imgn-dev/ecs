package be.imgn.ecs.docs.examples.providedvalues;

import org.jspecify.annotations.Nullable;

public class Cameras {
    private @Nullable Camera following;

    @PreFrame
    @ActiveCamera
    @Nullable
    Camera active() {
        return following;
    }

    void follow(@Nullable Camera camera) {
        following = camera;
    }
}
