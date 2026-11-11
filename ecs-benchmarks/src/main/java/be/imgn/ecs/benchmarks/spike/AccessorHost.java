package be.imgn.ecs.benchmarks.spike;

import org.openjdk.jmh.annotations.CompilerControl;

/** The user's host class in the accessor model: system methods over component interfaces. */
final class AccessorHost {

    void move(PositionView position, VelocityView velocity, float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @CompilerControl(CompilerControl.Mode.DONT_INLINE)
    void moveLarge(PositionView position, VelocityView velocity, float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    void copy(OneView out, WideView wide) {
        out.value(out.value() + wide.f3());
    }
}
