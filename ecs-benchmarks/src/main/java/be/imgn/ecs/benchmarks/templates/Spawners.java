package be.imgn.ecs.benchmarks.templates;

import be.imgn.ecs.benchmarks.components.$Flying$$Component;
import be.imgn.ecs.benchmarks.components.$Hostile$$Component;
import be.imgn.ecs.benchmarks.components.$Look$$Component;
import be.imgn.ecs.benchmarks.components.$LookFields$$Component;
import be.imgn.ecs.benchmarks.components.$Pace$$Component;
import be.imgn.ecs.benchmarks.components.$PaceFields$$Component;
import be.imgn.ecs.benchmarks.components.$Place$$Component;
import be.imgn.ecs.benchmarks.components.$Place$$Impl;
import be.imgn.ecs.benchmarks.components.$PlaceFields$$Component;
import be.imgn.ecs.benchmarks.components.$PlaceFields$$Impl;
import be.imgn.ecs.benchmarks.components.$Stake$$Component;
import be.imgn.ecs.benchmarks.components.$Stake$$Impl;
import be.imgn.ecs.benchmarks.components.$StakeFields$$Component;
import be.imgn.ecs.benchmarks.components.$StakeFields$$Impl;
import be.imgn.ecs.benchmarks.components.$Vital$$Component;
import be.imgn.ecs.benchmarks.components.$VitalFields$$Component;
import be.imgn.ecs.benchmarks.components.$Ward$$Component;
import be.imgn.ecs.benchmarks.components.$Ward$$Impl;
import be.imgn.ecs.benchmarks.components.$WardFields$$Component;
import be.imgn.ecs.benchmarks.components.$WardFields$$Impl;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.Table;

/// The shapes of [Spawner]: the accessor and field shapes through the generated views, and the idiomatic one
/// indexing the columns directly.
final class Spawners {

    private Spawners() {}

    static ComponentDescriptor[] descriptors(boolean observed, boolean fields) {
        if (fields) {
            return new ComponentDescriptor[] {
                observed ? new $StakeFields$$Component() : new $PlaceFields$$Component(),
                new $PaceFields$$Component(),
                observed ? new $WardFields$$Component() : new $VitalFields$$Component(),
                new $LookFields$$Component(),
                new $Hostile$$Component(),
                new $Flying$$Component()
            };
        }
        return new ComponentDescriptor[] {
            observed ? new $Stake$$Component() : new $Place$$Component(),
            new $Pace$$Component(),
            observed ? new $Ward$$Component() : new $Vital$$Component(),
            new $Look$$Component(),
            new $Hostile$$Component(),
            new $Flying$$Component()
        };
    }

    /// The accessor shape.
    static final class Accessor extends Spawner {
        private final TemplateHost host;
        private final $Place$$Impl place = new $Place$$Impl();
        private final $Stake$$Impl stake = new $Stake$$Impl();
        private final $Ward$$Impl ward = new $Ward$$Impl();
        private final boolean observed;

        Accessor(TemplateHost host, boolean observed) {
            super(descriptors(observed, false), observed);
            this.host = host;
            this.observed = observed;
        }

        @Override
        void place(Table table, int row, float x, float y) {
            if (observed) {
                stake.$attach(table, table.column(PLACE));
                stake.$row(row);
                stake.x(x);
                stake.y(y);
            } else {
                place.$attach(table, table.column(PLACE));
                place.$row(row);
                place.x(x);
                place.y(y);
            }
        }

        @Override
        void ward(Table table, long[] spawned, int count) {
            ward.$attach(table, table.column(VITAL));
            var first = table.size() - count;
            for (var k = 0; k < count; k++) {
                ward.$row(first + k);
                host.ward(ward);
            }
        }
    }

    /// The field shape.
    static final class Field extends Spawner {
        private final TemplateHost host;
        private final $PlaceFields$$Impl place = new $PlaceFields$$Impl();
        private final $StakeFields$$Impl stake = new $StakeFields$$Impl();
        private final $WardFields$$Impl ward = new $WardFields$$Impl();
        private final boolean observed;

        Field(TemplateHost host, boolean observed) {
            super(descriptors(observed, true), observed);
            this.host = host;
            this.observed = observed;
        }

        @Override
        void place(Table table, int row, float x, float y) {
            if (observed) {
                stake.$attach(table, table.column(PLACE));
                stake.$row(row);
                stake.x = x;
                stake.y = y;
                stake.$store();
            } else {
                place.$attach(table, table.column(PLACE));
                place.$row(row);
                place.x = x;
                place.y = y;
                place.$store();
            }
        }

        @Override
        void ward(Table table, long[] spawned, int count) {
            ward.$attach(table, table.column(VITAL));
            var first = table.size() - count;
            for (var k = 0; k < count; k++) {
                ward.$row(first + k);
                ward.$load();
                host.wardFields(ward);
                ward.$store();
            }
        }
    }

    /// The idiomatic shape, over the accessor shape's layout.
    static final class Idiomatic extends Spawner {

        Idiomatic(boolean observed) {
            super(descriptors(observed, false), observed);
        }

        @Override
        void place(Table table, int row, float x, float y) {
            var first = table.column(PLACE);
            table.floats(first)[row] = x;
            table.floats(first + 1)[row] = y;
        }

        @Override
        void ward(Table table, long[] spawned, int count) {
            var points = table.ints(table.column(VITAL));
            for (int row = table.size() - count, n = table.size(); row < n; row++) {
                points[row]++;
            }
        }
    }
}
