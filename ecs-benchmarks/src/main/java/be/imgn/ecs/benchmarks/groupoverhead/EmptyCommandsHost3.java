package be.imgn.ecs.benchmarks.groupoverhead;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Delta;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;

/// Host 3 of 8: [GroupHost3]'s eight systems, each also taking a buffer and a `@Read` store it does not use; the
/// last one, the group's 32nd of 64, is `@Flush`.
final class EmptyCommandsHost3 {

    @EmptyCommandsAccessor
    void move0(
            Position position,
            @Read Velocity velocity,
            @Delta float delta,
            Commands commands,
            @Read Store<Position> positions) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @EmptyCommandsAccessor
    void move1(
            Position position,
            @Read Velocity velocity,
            @Delta float delta,
            Commands commands,
            @Read Store<Position> positions) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @EmptyCommandsAccessor
    void move2(
            Position position,
            @Read Velocity velocity,
            @Delta float delta,
            Commands commands,
            @Read Store<Position> positions) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @EmptyCommandsAccessor
    void move3(
            Position position,
            @Read Velocity velocity,
            @Delta float delta,
            Commands commands,
            @Read Store<Position> positions) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @EmptyCommandsAccessor
    void move4(
            Position position,
            @Read Velocity velocity,
            @Delta float delta,
            Commands commands,
            @Read Store<Position> positions) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @EmptyCommandsAccessor
    void move5(
            Position position,
            @Read Velocity velocity,
            @Delta float delta,
            Commands commands,
            @Read Store<Position> positions) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @EmptyCommandsAccessor
    void move6(
            Position position,
            @Read Velocity velocity,
            @Delta float delta,
            Commands commands,
            @Read Store<Position> positions) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @EmptyCommandsAccessor
    @Flush
    void move7(
            Position position,
            @Read Velocity velocity,
            @Delta float delta,
            Commands commands,
            @Read Store<Position> positions) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }
}
