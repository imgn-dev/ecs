package be.imgn.ecs.docs.examples.systems;

public class Bounds {
    @Settle
    void clamp(Position position) {
        position.x(Math.clamp(position.x(), 0, 100));
        position.y(Math.clamp(position.y(), 0, 100));
    }
}
