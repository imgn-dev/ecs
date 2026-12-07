package be.imgn.ecs.tests.values;

import be.imgn.ecs.Standalone;
import be.imgn.inject.Inject;
import org.jspecify.annotations.Nullable;

/// The vision's standalone provider of the active camera, ticked by the loop when the scene changes.
public final class Cameras {

    private final Scene scene;

    /// Creates the host.
    ///
    /// @param scene the scene
    @Inject
    public Cameras(Scene scene) {
        this.scene = scene;
    }

    @Standalone
    @ActiveCamera
    @Nullable
    Camera selectCamera() {
        return scene.activeCamera();
    }
}
