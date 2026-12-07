package be.imgn.ecs.benchmarks.groupoverhead;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Store;
import be.imgn.ecs.benchmarks.components.$Position$$Store;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionBaseline;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.ecs.benchmarks.components.VelocityBaseline;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;
import java.util.List;

/// The hand-written loops of [EmptyCommandsHost2]'s eight systems, one class each, as the generated systems are,
/// each passing a buffer and a store of its own, created as the generated contributions create theirs.
final class EmptyCommandsLoops2 {
    private EmptyCommandsLoops2() {}

    /// Creates the eight loops, in the host's declaration order.
    static GeneratedSystem[] create(EmptyCommandsHost2 host, EngineContext context, int position, int velocity) {
        return new GeneratedSystem[] {
            new Move0(info(Move0.class, "move0"), host, context, position, velocity),
            new Move1(info(Move1.class, "move1"), host, context, position, velocity),
            new Move2(info(Move2.class, "move2"), host, context, position, velocity),
            new Move3(info(Move3.class, "move3"), host, context, position, velocity),
            new Move4(info(Move4.class, "move4"), host, context, position, velocity),
            new Move5(info(Move5.class, "move5"), host, context, position, velocity),
            new Move6(info(Move6.class, "move6"), host, context, position, velocity),
            new Move7(info(Move7.class, "move7"), host, context, position, velocity)
        };
    }

    /// Returns the eight loops' metadata, in the order of [#create].
    static List<SystemInfo> infos() {
        return List.of(
                info(Move0.class, "move0"),
                info(Move1.class, "move1"),
                info(Move2.class, "move2"),
                info(Move3.class, "move3"),
                info(Move4.class, "move4"),
                info(Move5.class, "move5"),
                info(Move6.class, "move6"),
                info(Move7.class, "move7"));
    }

    // Named after the loop, not the host, so the engine gives each loop a buffer of its own.
    private static SystemInfo info(Class<?> loop, String method) {
        return baseline(loop.getName(), method, Position.class.getName(), Velocity.class.getName());
    }

    private static final class Move0 extends GeneratedSystem {
        private final EmptyCommandsHost2 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();
        private final Commands commands;
        private final Store<Position> positions;

        Move0(SystemInfo info, EmptyCommandsHost2 host, EngineContext context, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
            commands = context.commands(info);
            positions = new $Position$$Store(context.stores(), position, true, commands);
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.attach(table, table.column(position));
                c1.attach(table, table.column(velocity));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    c1.row(row);
                    host.move0(c0, c1, delta, commands, positions);
                }
            }
        }
    }

    private static final class Move1 extends GeneratedSystem {
        private final EmptyCommandsHost2 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();
        private final Commands commands;
        private final Store<Position> positions;

        Move1(SystemInfo info, EmptyCommandsHost2 host, EngineContext context, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
            commands = context.commands(info);
            positions = new $Position$$Store(context.stores(), position, true, commands);
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.attach(table, table.column(position));
                c1.attach(table, table.column(velocity));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    c1.row(row);
                    host.move1(c0, c1, delta, commands, positions);
                }
            }
        }
    }

    private static final class Move2 extends GeneratedSystem {
        private final EmptyCommandsHost2 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();
        private final Commands commands;
        private final Store<Position> positions;

        Move2(SystemInfo info, EmptyCommandsHost2 host, EngineContext context, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
            commands = context.commands(info);
            positions = new $Position$$Store(context.stores(), position, true, commands);
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.attach(table, table.column(position));
                c1.attach(table, table.column(velocity));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    c1.row(row);
                    host.move2(c0, c1, delta, commands, positions);
                }
            }
        }
    }

    private static final class Move3 extends GeneratedSystem {
        private final EmptyCommandsHost2 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();
        private final Commands commands;
        private final Store<Position> positions;

        Move3(SystemInfo info, EmptyCommandsHost2 host, EngineContext context, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
            commands = context.commands(info);
            positions = new $Position$$Store(context.stores(), position, true, commands);
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.attach(table, table.column(position));
                c1.attach(table, table.column(velocity));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    c1.row(row);
                    host.move3(c0, c1, delta, commands, positions);
                }
            }
        }
    }

    private static final class Move4 extends GeneratedSystem {
        private final EmptyCommandsHost2 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();
        private final Commands commands;
        private final Store<Position> positions;

        Move4(SystemInfo info, EmptyCommandsHost2 host, EngineContext context, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
            commands = context.commands(info);
            positions = new $Position$$Store(context.stores(), position, true, commands);
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.attach(table, table.column(position));
                c1.attach(table, table.column(velocity));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    c1.row(row);
                    host.move4(c0, c1, delta, commands, positions);
                }
            }
        }
    }

    private static final class Move5 extends GeneratedSystem {
        private final EmptyCommandsHost2 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();
        private final Commands commands;
        private final Store<Position> positions;

        Move5(SystemInfo info, EmptyCommandsHost2 host, EngineContext context, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
            commands = context.commands(info);
            positions = new $Position$$Store(context.stores(), position, true, commands);
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.attach(table, table.column(position));
                c1.attach(table, table.column(velocity));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    c1.row(row);
                    host.move5(c0, c1, delta, commands, positions);
                }
            }
        }
    }

    private static final class Move6 extends GeneratedSystem {
        private final EmptyCommandsHost2 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();
        private final Commands commands;
        private final Store<Position> positions;

        Move6(SystemInfo info, EmptyCommandsHost2 host, EngineContext context, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
            commands = context.commands(info);
            positions = new $Position$$Store(context.stores(), position, true, commands);
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.attach(table, table.column(position));
                c1.attach(table, table.column(velocity));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    c1.row(row);
                    host.move6(c0, c1, delta, commands, positions);
                }
            }
        }
    }

    private static final class Move7 extends GeneratedSystem {
        private final EmptyCommandsHost2 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();
        private final Commands commands;
        private final Store<Position> positions;

        Move7(SystemInfo info, EmptyCommandsHost2 host, EngineContext context, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
            commands = context.commands(info);
            positions = new $Position$$Store(context.stores(), position, true, commands);
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.attach(table, table.column(position));
                c1.attach(table, table.column(velocity));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    c1.row(row);
                    host.move7(c0, c1, delta, commands, positions);
                }
            }
        }
    }
}
