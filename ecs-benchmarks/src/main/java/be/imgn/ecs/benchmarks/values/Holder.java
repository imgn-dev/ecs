package be.imgn.ecs.benchmarks.values;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The shared injected holder of the host-field variants: a provider stores into it, the consumer reads it.
@Singleton
final class Holder {
    private float alpha;
    private Camera camera = new Camera(0, 0);

    @Inject
    Holder() {}

    float alpha() {
        return alpha;
    }

    void alpha(float alpha) {
        this.alpha = alpha;
    }

    Camera camera() {
        return camera;
    }

    void camera(Camera camera) {
        this.camera = camera;
    }
}
