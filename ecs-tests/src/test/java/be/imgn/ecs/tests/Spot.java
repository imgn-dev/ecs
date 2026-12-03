package be.imgn.ecs.tests;

import be.imgn.ecs.tests.components.Position;

/// The user's own implementation of `Position`, on fields of its own: stores copy it through its accessors like any
/// other value.
final class Spot implements Position {

    private float x;
    private float y;

    Spot() {}

    Spot(float x, float y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public float x() {
        return x;
    }

    @Override
    public void x(float x) {
        this.x = x;
    }

    @Override
    public float y() {
        return y;
    }

    @Override
    public void y(float y) {
        this.y = y;
    }
}
