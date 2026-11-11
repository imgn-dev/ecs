package be.imgn.ecs.benchmarks.spike;

import be.imgn.ecs.benchmarks.spike.components.One;
import be.imgn.ecs.benchmarks.spike.components.Position;
import be.imgn.ecs.benchmarks.spike.components.Velocity;
import be.imgn.ecs.benchmarks.spike.components.Wide;
import org.openjdk.jmh.annotations.CompilerControl;

/** The user's host class in the flyweight model: system methods over plain component classes. */
final class FlyweightHost {

    void move(Position position, Velocity velocity, float delta) {
        position.x += velocity.dx * delta;
        position.y += velocity.dy * delta;
    }

    @CompilerControl(CompilerControl.Mode.DONT_INLINE)
    void moveLarge(Position position, Velocity velocity, float delta) {
        position.x += velocity.dx * delta;
        position.y += velocity.dy * delta;
    }

    void copy(One out, Wide wide) {
        out.value += wide.f3;
    }
}
