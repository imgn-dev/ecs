package be.imgn.ecs.tests;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// An application service a host depends on, which tests replace through an injector override.
@Singleton
public final class PhysicsSettings {

    private final float timeScale;

    @Inject
    public PhysicsSettings() {
        this(1f);
    }

    public PhysicsSettings(float timeScale) {
        this.timeScale = timeScale;
    }

    public float timeScale() {
        return timeScale;
    }
}
