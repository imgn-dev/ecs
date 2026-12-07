package be.imgn.ecs.benchmarks.phased;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.components.One;
import be.imgn.ecs.benchmarks.components.OneBaseline;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionBaseline;
import be.imgn.ecs.benchmarks.components.Target;
import be.imgn.ecs.benchmarks.components.TargetBaseline;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.ecs.benchmarks.components.VelocityBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// The hand-written loops of [UpdateAccessor]'s four systems, one class each, as the generated systems are, so the call
/// to `run` dispatches over as many classes and each loop calls its host method monomorphically.
final class UpdateAccessorLoops {
    private UpdateAccessorLoops() {}

    /// Creates the four loops, in the host's declaration order.
    ///
    /// @param host the host whose methods the loops call
    /// @param ids the component ids of the shape's `Position`, `Velocity`, `One` and `Target`, in that order
    static GeneratedSystem[] create(UpdateAccessor host, int[] ids) {
        return new GeneratedSystem[] {
            new Move(info("move", Position.class, Velocity.class), host, ids),
            new Weigh(info("weigh", One.class, Position.class, Velocity.class), host, ids),
            new Aim(info("aim", Target.class, Position.class, Velocity.class, One.class), host, ids),
            new Damp(info("damp", Velocity.class, One.class), host, ids)
        };
    }

    private static SystemInfo info(String method, Class<?>... components) {
        var names = new String[components.length];
        for (var i = 0; i < components.length; i++) {
            names[i] = components[i].getName();
        }
        return baseline(UpdateAccessorLoops.class.getName(), method, names);
    }

    private static final class Move extends GeneratedSystem {
        private final UpdateAccessor host;
        private final int id0;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int id1;
        private final VelocityBaseline c1 = new VelocityBaseline();

        Move(SystemInfo info, UpdateAccessor host, int[] ids) {
            super(info, host);
            this.host = host;
            this.id0 = ids[0];
            this.id1 = ids[1];
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.attach(table, table.column(id0));
                c1.attach(table, table.column(id1));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    c1.row(row);
                    host.move(c0, c1, delta);
                }
            }
        }
    }

    private static final class Weigh extends GeneratedSystem {
        private final UpdateAccessor host;
        private final int id0;
        private final OneBaseline c0 = new OneBaseline();
        private final int id1;
        private final PositionBaseline c1 = new PositionBaseline();
        private final int id2;
        private final VelocityBaseline c2 = new VelocityBaseline();

        Weigh(SystemInfo info, UpdateAccessor host, int[] ids) {
            super(info, host);
            this.host = host;
            this.id0 = ids[2];
            this.id1 = ids[0];
            this.id2 = ids[1];
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.attach(table, table.column(id0));
                c1.attach(table, table.column(id1));
                c2.attach(table, table.column(id2));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    c1.row(row);
                    c2.row(row);
                    host.weigh(c0, c1, c2);
                }
            }
        }
    }

    private static final class Aim extends GeneratedSystem {
        private final UpdateAccessor host;
        private final int id0;
        private final TargetBaseline c0 = new TargetBaseline();
        private final int id1;
        private final PositionBaseline c1 = new PositionBaseline();
        private final int id2;
        private final VelocityBaseline c2 = new VelocityBaseline();
        private final int id3;
        private final OneBaseline c3 = new OneBaseline();

        Aim(SystemInfo info, UpdateAccessor host, int[] ids) {
            super(info, host);
            this.host = host;
            this.id0 = ids[Kernels.TARGET];
            this.id1 = ids[0];
            this.id2 = ids[1];
            this.id3 = ids[2];
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.attach(table, table.column(id0));
                c1.attach(table, table.column(id1));
                c2.attach(table, table.column(id2));
                c3.attach(table, table.column(id3));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    c1.row(row);
                    c2.row(row);
                    c3.row(row);
                    host.aim(c0, c1, c2, c3);
                }
            }
        }
    }

    private static final class Damp extends GeneratedSystem {
        private final UpdateAccessor host;
        private final int id0;
        private final VelocityBaseline c0 = new VelocityBaseline();
        private final int id1;
        private final OneBaseline c1 = new OneBaseline();

        Damp(SystemInfo info, UpdateAccessor host, int[] ids) {
            super(info, host);
            this.host = host;
            this.id0 = ids[1];
            this.id1 = ids[2];
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.attach(table, table.column(id0));
                c1.attach(table, table.column(id1));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    c1.row(row);
                    host.damp(c0, c1, delta);
                }
            }
        }
    }
}
