package be.imgn.ecs.tests.values;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import org.jspecify.annotations.Nullable;

/// The scene of the vision's culling example: the camera it renders through, if any.
@Singleton
public final class Scene {

    private @Nullable Camera activeCamera;

    /// Creates a scene with no camera.
    @Inject
    public Scene() {}

    /// Returns the camera the scene renders through.
    ///
    /// @return the camera, or `null` if none
    public @Nullable Camera activeCamera() {
        return activeCamera;
    }

    /// Sets the camera the scene renders through.
    ///
    /// @param camera the camera, or `null` for none
    public void activeCamera(@Nullable Camera camera) {
        activeCamera = camera;
    }
}
