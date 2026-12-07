package be.imgn.ecs.benchmarks.relations;

import be.imgn.ecs.$ChildOf$$Component;
import be.imgn.ecs.benchmarks.components.$Bound$$Component;
import be.imgn.ecs.benchmarks.components.$Doom$$Component;
import be.imgn.ecs.benchmarks.components.$DoomFields$$Component;
import be.imgn.ecs.benchmarks.components.$Global$$Component;
import be.imgn.ecs.benchmarks.components.$Global$$Impl;
import be.imgn.ecs.benchmarks.components.$GlobalFields$$Component;
import be.imgn.ecs.benchmarks.components.$GlobalFields$$Impl;
import be.imgn.ecs.benchmarks.components.$Local$$Component;
import be.imgn.ecs.benchmarks.components.$Local$$Impl;
import be.imgn.ecs.benchmarks.components.$LocalFields$$Component;
import be.imgn.ecs.benchmarks.components.$LocalFields$$Impl;
import be.imgn.ecs.spi.Table;

/// The shapes of [Forest]: the accessor and field shapes through the generated views, placed on a node's table and
/// row as a store places them, and the idiomatic one indexing the columns directly.
final class Forests {

    private Forests() {}

    /// The accessor shape.
    static final class Accessor extends Forest {
        private final $Local$$Impl local = new $Local$$Impl();
        private final $Global$$Impl global = new $Global$$Impl();
        private final $Local$$Impl c0 = new $Local$$Impl();
        private final $Global$$Impl c1 = new $Global$$Impl();

        Accessor() {
            super(
                    new $Local$$Component(),
                    new $Global$$Component(),
                    new $ChildOf$$Component(),
                    new $Doom$$Component(),
                    new $Bound$$Component());
        }

        @Override
        void global(Table table, int row, float x, float y) {
            global.$attach(table, table.column(GLOBAL));
            global.$row(row);
            global.x(x);
            global.y(y);
        }

        @Override
        float localX(Table table, int row) {
            local.$attach(table, table.column(LOCAL));
            local.$row(row);
            return local.x();
        }

        @Override
        float localY(Table table, int row) {
            local.$attach(table, table.column(LOCAL));
            local.$row(row);
            return local.y();
        }

        @Override
        void move(Table table, float delta) {
            c0.$attach(table, table.column(LOCAL));
            c1.$attach(table, table.column(GLOBAL));
            for (int row = 0, n = table.size(); row < n; row++) {
                c0.$row(row);
                c1.$row(row);
                c0.x(c0.x() + c1.x() * delta);
                c0.y(c0.y() + c1.y() * delta);
            }
        }
    }

    /// The field shape.
    static final class Field extends Forest {
        private final $LocalFields$$Impl local = new $LocalFields$$Impl();
        private final $GlobalFields$$Impl global = new $GlobalFields$$Impl();
        private final $LocalFields$$Impl c0 = new $LocalFields$$Impl();
        private final $GlobalFields$$Impl c1 = new $GlobalFields$$Impl();

        Field() {
            super(
                    new $LocalFields$$Component(),
                    new $GlobalFields$$Component(),
                    new $ChildOf$$Component(),
                    new $DoomFields$$Component(),
                    new $Bound$$Component());
        }

        @Override
        void global(Table table, int row, float x, float y) {
            global.$attach(table, table.column(GLOBAL));
            global.$row(row);
            global.x = x;
            global.y = y;
            global.$store();
        }

        @Override
        float localX(Table table, int row) {
            local.$attach(table, table.column(LOCAL));
            local.$row(row);
            local.$load();
            return local.x;
        }

        @Override
        float localY(Table table, int row) {
            return local.y;
        }

        @Override
        void move(Table table, float delta) {
            c0.$attach(table, table.column(LOCAL));
            c1.$attach(table, table.column(GLOBAL));
            for (int row = 0, n = table.size(); row < n; row++) {
                c0.$row(row);
                c1.$row(row);
                c0.$load();
                c1.$load();
                c0.x += c1.x * delta;
                c0.y += c1.y * delta;
                c0.$store();
            }
        }
    }

    /// The idiomatic shape, over the accessor shape's layout.
    static final class Idiomatic extends Forest {

        Idiomatic() {
            super(
                    new $Local$$Component(),
                    new $Global$$Component(),
                    new $ChildOf$$Component(),
                    new $Doom$$Component(),
                    new $Bound$$Component());
        }

        @Override
        void global(Table table, int row, float x, float y) {
            var first = table.column(GLOBAL);
            table.floats(first)[row] = x;
            table.floats(first + 1)[row] = y;
        }

        @Override
        float localX(Table table, int row) {
            return table.floats(table.column(LOCAL))[row];
        }

        @Override
        float localY(Table table, int row) {
            return table.floats(table.column(LOCAL) + 1)[row];
        }

        @Override
        void move(Table table, float delta) {
            var local = table.column(LOCAL);
            var global = table.column(GLOBAL);
            var x = table.floats(local);
            var y = table.floats(local + 1);
            var dx = table.floats(global);
            var dy = table.floats(global + 1);
            for (int row = 0, n = table.size(); row < n; row++) {
                x[row] += dx[row] * delta;
                y[row] += dy[row] * delta;
            }
        }
    }
}
