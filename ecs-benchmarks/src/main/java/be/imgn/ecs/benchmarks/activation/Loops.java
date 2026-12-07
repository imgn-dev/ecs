package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.$Position$$Impl;
import be.imgn.ecs.benchmarks.components.$PositionFields$$Impl;
import be.imgn.ecs.benchmarks.components.$Velocity$$Impl;
import be.imgn.ecs.benchmarks.components.$VelocityFields$$Impl;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;
import java.util.Arrays;

/// The hand-written loops of the milestone 5 benchmarks: W1's `move` over the tables the engine matches to them, with
/// the generated component views of each shape (the flyweight structure, attached per table and placed per row), or
/// indexing the columns directly.
final class Loops {

    private Loops() {}

    /// The accessor-shape loop.
    static final class Accessor extends GeneratedSystem {
        private final int position;
        private final int velocity;
        private final $Position$$Impl c0 = new $Position$$Impl();
        private final $Velocity$$Impl c1 = new $Velocity$$Impl();

        Accessor(SystemInfo info, int position, int velocity) {
            super(info, Harness.NO_HOST);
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
                c0.$attach(table, table.column(position));
                c1.$attach(table, table.column(velocity));
                for (int row = 0; row < n; row++) {
                    c0.$row(row);
                    c1.$row(row);
                    AccessorHost.move(c0, c1, delta);
                }
            }
        }
    }

    /// The field-shape loop: the views loaded before the call, `Position` written back after it.
    static final class Field extends GeneratedSystem {
        private final int position;
        private final int velocity;
        private final $PositionFields$$Impl c0 = new $PositionFields$$Impl();
        private final $VelocityFields$$Impl c1 = new $VelocityFields$$Impl();

        Field(SystemInfo info, int position, int velocity) {
            super(info, Harness.NO_HOST);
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
                c0.$attach(table, table.column(position));
                c1.$attach(table, table.column(velocity));
                for (int row = 0; row < n; row++) {
                    c0.$row(row);
                    c1.$row(row);
                    c0.$load();
                    c1.$load();
                    FieldHost.move(c0, c1, delta);
                    c0.$store();
                }
            }
        }
    }

    /// The idiomatic loop over the accessor shape's columns.
    static final class Idiomatic extends GeneratedSystem {
        private final int position;
        private final int velocity;

        Idiomatic(SystemInfo info, int position, int velocity) {
            super(info, Harness.NO_HOST);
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
                var p = table.column(position);
                var v = table.column(velocity);
                var x = table.floats(p);
                var y = table.floats(p + 1);
                var dx = table.floats(v);
                var dy = table.floats(v + 1);
                for (int row = 0; row < n; row++) {
                    x[row] += dx[row] * delta;
                    y[row] += dy[row] * delta;
                }
            }
        }
    }

    /// Loops run in order, each behind one `boolean` check, as a group runs its systems.
    static final class Switched {
        private final GeneratedSystem[] loops;
        private final boolean[] active;

        Switched(GeneratedSystem[] loops) {
            this.loops = loops.clone();
            active = new boolean[loops.length];
            Arrays.fill(active, true);
        }

        void deactivate(int index) {
            active[index] = false;
        }

        void run(float delta) {
            var loops = this.loops;
            var active = this.active;
            for (int i = 0; i < loops.length; i++) {
                if (active[i]) {
                    loops[i].run(delta);
                }
            }
        }
    }
}
