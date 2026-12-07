package be.imgn.ecs.benchmarks.iteration;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.PositionFieldsBaseline;
import be.imgn.ecs.benchmarks.components.VelocityFields;
import be.imgn.ecs.benchmarks.components.VelocityFieldsBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// The hand-written loops of [PhasedFieldHost]'s three systems, one class each, as the generated systems are.
final class PhasedFieldBaselines {
    private PhasedFieldBaselines() {}

    /// Creates the three loops, in the group's defined order: `drag`, `move`, `bound`.
    static GeneratedSystem[] create(PhasedFieldHost host, int position, int velocity) {
        return new GeneratedSystem[] {
            new Drag(info("drag", VelocityFields.class.getName()), host, velocity),
            new Move(
                    info("move", PositionFields.class.getName(), VelocityFields.class.getName()),
                    host,
                    position,
                    velocity),
            new Bound(info("bound", PositionFields.class.getName()), host, position)
        };
    }

    private static SystemInfo info(String method, String... components) {
        return baseline(PhasedFieldBaselines.class.getName(), method, components);
    }

    private static final class Drag extends GeneratedSystem {
        private final PhasedFieldHost host;
        private final int velocity;
        private final VelocityFieldsBaseline c0 = new VelocityFieldsBaseline();

        Drag(SystemInfo info, PhasedFieldHost host, int velocity) {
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
                    c0.load();
                    host.drag(c0, delta);
                    c0.store();
                }
            }
        }
    }

    private static final class Move extends GeneratedSystem {
        private final PhasedFieldHost host;
        private final int position;
        private final PositionFieldsBaseline c0 = new PositionFieldsBaseline();
        private final int velocity;
        private final VelocityFieldsBaseline c1 = new VelocityFieldsBaseline();

        Move(SystemInfo info, PhasedFieldHost host, int position, int velocity) {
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
                    c0.load();
                    c1.load();
                    host.move(c0, c1, delta);
                    c0.store();
                }
            }
        }
    }

    private static final class Bound extends GeneratedSystem {
        private final PhasedFieldHost host;
        private final int position;
        private final PositionFieldsBaseline c0 = new PositionFieldsBaseline();

        Bound(SystemInfo info, PhasedFieldHost host, int position) {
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
                    c0.load();
                    host.bound(c0);
                    c0.store();
                }
            }
        }
    }
}
