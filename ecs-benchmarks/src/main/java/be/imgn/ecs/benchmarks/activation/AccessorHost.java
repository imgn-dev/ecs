package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;

/// The accessor-shape host of `ActivationBenchmark`: 32 systems, each W1's `move`.
final class AccessorHost {

    /// W1's `move`, the body of every system and of every baseline loop.
    static void move(Position position, Velocity velocity, float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @ActivationAccessor
    void m00(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m01(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m02(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m03(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m04(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m05(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m06(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m07(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m08(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m09(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m10(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m11(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m12(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m13(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m14(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m15(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m16(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m17(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m18(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m19(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m20(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m21(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m22(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m23(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m24(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m25(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m26(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m27(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m28(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m29(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m30(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationAccessor
    void m31(Position position, @Read Velocity velocity, @Delta float delta) {
        move(position, velocity, delta);
    }
}
