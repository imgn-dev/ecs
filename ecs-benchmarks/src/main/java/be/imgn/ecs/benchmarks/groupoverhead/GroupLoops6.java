package be.imgn.ecs.benchmarks.groupoverhead;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionBaseline;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.ecs.benchmarks.components.VelocityBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// The hand-written loops of [GroupHost6]'s eight systems, one class each, as the generated systems are, so the
/// call to `run` dispatches over as many classes and each loop calls its host method monomorphically.
final class GroupLoops6 {
    private GroupLoops6() {}

    /// Creates the eight loops, in the host's declaration order.
    static GeneratedSystem[] create(GroupHost6 host, int position, int velocity) {
        return new GeneratedSystem[] {
            new Move0(info("move0"), host, position, velocity),
            new Move1(info("move1"), host, position, velocity),
            new Move2(info("move2"), host, position, velocity),
            new Move3(info("move3"), host, position, velocity),
            new Move4(info("move4"), host, position, velocity),
            new Move5(info("move5"), host, position, velocity),
            new Move6(info("move6"), host, position, velocity),
            new Move7(info("move7"), host, position, velocity)
        };
    }

    private static SystemInfo info(String method) {
        return baseline(GroupHost6.class.getName(), method, Position.class.getName(), Velocity.class.getName());
    }

    private static final class Move0 extends GeneratedSystem {
        private final GroupHost6 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();

        Move0(SystemInfo info, GroupHost6 host, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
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
                    host.move0(c0, c1, delta);
                }
            }
        }
    }

    private static final class Move1 extends GeneratedSystem {
        private final GroupHost6 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();

        Move1(SystemInfo info, GroupHost6 host, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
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
                    host.move1(c0, c1, delta);
                }
            }
        }
    }

    private static final class Move2 extends GeneratedSystem {
        private final GroupHost6 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();

        Move2(SystemInfo info, GroupHost6 host, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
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
                    host.move2(c0, c1, delta);
                }
            }
        }
    }

    private static final class Move3 extends GeneratedSystem {
        private final GroupHost6 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();

        Move3(SystemInfo info, GroupHost6 host, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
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
                    host.move3(c0, c1, delta);
                }
            }
        }
    }

    private static final class Move4 extends GeneratedSystem {
        private final GroupHost6 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();

        Move4(SystemInfo info, GroupHost6 host, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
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
                    host.move4(c0, c1, delta);
                }
            }
        }
    }

    private static final class Move5 extends GeneratedSystem {
        private final GroupHost6 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();

        Move5(SystemInfo info, GroupHost6 host, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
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
                    host.move5(c0, c1, delta);
                }
            }
        }
    }

    private static final class Move6 extends GeneratedSystem {
        private final GroupHost6 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();

        Move6(SystemInfo info, GroupHost6 host, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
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
                    host.move6(c0, c1, delta);
                }
            }
        }
    }

    private static final class Move7 extends GeneratedSystem {
        private final GroupHost6 host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();

        Move7(SystemInfo info, GroupHost6 host, int position, int velocity) {
            super(info, host);
            this.host = host;
            this.position = position;
            this.velocity = velocity;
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
                    host.move7(c0, c1, delta);
                }
            }
        }
    }
}
