package be.imgn.ecs.benchmarks.phased;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.components.OneFields;
import be.imgn.ecs.benchmarks.components.OneFieldsBaseline;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.PositionFieldsBaseline;
import be.imgn.ecs.benchmarks.components.TargetFields;
import be.imgn.ecs.benchmarks.components.TargetFieldsBaseline;
import be.imgn.ecs.benchmarks.components.VelocityFields;
import be.imgn.ecs.benchmarks.components.VelocityFieldsBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// The hand-written loops of [UpdateField]'s four systems, one class each, as the generated systems are, so the call to
/// `run` dispatches over as many classes and each loop calls its host method monomorphically.
final class UpdateFieldLoops {
    private UpdateFieldLoops() {}

    /// Creates the four loops, in the host's declaration order.
    ///
    /// @param host the host whose methods the loops call
    /// @param ids the component ids of the shape's `PositionFields`, `VelocityFields`, `OneFields` and
    /// `TargetFields`, in that order
    static GeneratedSystem[] create(UpdateField host, int[] ids) {
        return new GeneratedSystem[] {
            new Move(info("move", PositionFields.class, VelocityFields.class), host, ids),
            new Weigh(info("weigh", OneFields.class, PositionFields.class, VelocityFields.class), host, ids),
            new Aim(
                    info("aim", TargetFields.class, PositionFields.class, VelocityFields.class, OneFields.class),
                    host,
                    ids),
            new Damp(info("damp", VelocityFields.class, OneFields.class), host, ids)
        };
    }

    private static SystemInfo info(String method, Class<?>... components) {
        var names = new String[components.length];
        for (var i = 0; i < components.length; i++) {
            names[i] = components[i].getName();
        }
        return baseline(UpdateFieldLoops.class.getName(), method, names);
    }

    private static final class Move extends GeneratedSystem {
        private final UpdateField host;
        private final int id0;
        private final PositionFieldsBaseline c0 = new PositionFieldsBaseline();
        private final int id1;
        private final VelocityFieldsBaseline c1 = new VelocityFieldsBaseline();

        Move(SystemInfo info, UpdateField host, int[] ids) {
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
                    c0.load();
                    c1.load();
                    host.move(c0, c1, delta);
                    c0.store();
                }
            }
        }
    }

    private static final class Weigh extends GeneratedSystem {
        private final UpdateField host;
        private final int id0;
        private final OneFieldsBaseline c0 = new OneFieldsBaseline();
        private final int id1;
        private final PositionFieldsBaseline c1 = new PositionFieldsBaseline();
        private final int id2;
        private final VelocityFieldsBaseline c2 = new VelocityFieldsBaseline();

        Weigh(SystemInfo info, UpdateField host, int[] ids) {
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
                    c0.load();
                    c1.load();
                    c2.load();
                    host.weigh(c0, c1, c2);
                    c0.store();
                }
            }
        }
    }

    private static final class Aim extends GeneratedSystem {
        private final UpdateField host;
        private final int id0;
        private final TargetFieldsBaseline c0 = new TargetFieldsBaseline();
        private final int id1;
        private final PositionFieldsBaseline c1 = new PositionFieldsBaseline();
        private final int id2;
        private final VelocityFieldsBaseline c2 = new VelocityFieldsBaseline();
        private final int id3;
        private final OneFieldsBaseline c3 = new OneFieldsBaseline();

        Aim(SystemInfo info, UpdateField host, int[] ids) {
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
                    c0.load();
                    c1.load();
                    c2.load();
                    c3.load();
                    host.aim(c0, c1, c2, c3);
                    c0.store();
                }
            }
        }
    }

    private static final class Damp extends GeneratedSystem {
        private final UpdateField host;
        private final int id0;
        private final VelocityFieldsBaseline c0 = new VelocityFieldsBaseline();
        private final int id1;
        private final OneFieldsBaseline c1 = new OneFieldsBaseline();

        Damp(SystemInfo info, UpdateField host, int[] ids) {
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
                    c0.load();
                    c1.load();
                    host.damp(c0, c1, delta);
                    c0.store();
                }
            }
        }
    }
}
