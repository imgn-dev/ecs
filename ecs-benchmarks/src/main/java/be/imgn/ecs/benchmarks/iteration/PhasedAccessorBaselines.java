package be.imgn.ecs.benchmarks.iteration;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionBaseline;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.ecs.benchmarks.components.VelocityBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// The hand-written loops of [PhasedAccessorHost]'s three systems, one class each, as the generated systems are.
final class PhasedAccessorBaselines {
    private PhasedAccessorBaselines() {}

    /// Creates the three loops, in the group's defined order: `drag`, `move`, `bound`.
    static GeneratedSystem[] create(PhasedAccessorHost host, int position, int velocity) {
        return new GeneratedSystem[] {
            new Drag(info("drag", Velocity.class.getName()), host, velocity),
            new Move(info("move", Position.class.getName(), Velocity.class.getName()), host, position, velocity),
            new Bound(info("bound", Position.class.getName()), host, position)
        };
    }

    private static SystemInfo info(String method, String... components) {
        return baseline(PhasedAccessorBaselines.class.getName(), method, components);
    }

    private static final class Drag extends GeneratedSystem {
        private final PhasedAccessorHost host;
        private final int velocity;
        private final VelocityBaseline c0 = new VelocityBaseline();

        Drag(SystemInfo info, PhasedAccessorHost host, int velocity) {
            super(info, host);
            this.host = host;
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
                c0.attach(table, table.column(velocity));
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    host.drag(c0, delta);
                }
            }
        }
    }

    private static final class Move extends GeneratedSystem {
        private final PhasedAccessorHost host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();
        private final int velocity;
        private final VelocityBaseline c1 = new VelocityBaseline();

        Move(SystemInfo info, PhasedAccessorHost host, int position, int velocity) {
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
                    host.move(c0, c1, delta);
                }
            }
        }
    }

    private static final class Bound extends GeneratedSystem {
        private final PhasedAccessorHost host;
        private final int position;
        private final PositionBaseline c0 = new PositionBaseline();

        Bound(SystemInfo info, PhasedAccessorHost host, int position) {
            super(info, host);
            this.host = host;
            this.position = position;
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
                for (int row = 0; row < n; row++) {
                    c0.row(row);
                    host.bound(c0);
                }
            }
        }
    }
}
