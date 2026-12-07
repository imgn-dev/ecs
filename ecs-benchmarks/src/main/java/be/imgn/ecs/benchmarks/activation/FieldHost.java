package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.VelocityFields;

/// The field-shape host of `ActivationBenchmark`: 32 systems, each W1's `move`.
final class FieldHost {

    /// W1's `move`, the body of every system and of every baseline loop.
    static void move(PositionFields position, VelocityFields velocity, float delta) {
        position.x += velocity.dx * delta;
        position.y += velocity.dy * delta;
    }

    @ActivationField
    void m00(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m01(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m02(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m03(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m04(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m05(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m06(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m07(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m08(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m09(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m10(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m11(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m12(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m13(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m14(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m15(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m16(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m17(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m18(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m19(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m20(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m21(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m22(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m23(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m24(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m25(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m26(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m27(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m28(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m29(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m30(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }

    @ActivationField
    void m31(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        move(position, velocity, delta);
    }
}
