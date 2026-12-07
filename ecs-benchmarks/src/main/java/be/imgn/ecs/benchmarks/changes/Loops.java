package be.imgn.ecs.benchmarks.changes;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.$Drift$$Impl;
import be.imgn.ecs.benchmarks.components.$DriftFields$$Impl;
import be.imgn.ecs.benchmarks.components.$Glide$$Impl;
import be.imgn.ecs.benchmarks.components.$GlideFields$$Impl;
import be.imgn.ecs.benchmarks.components.$Spot$$Impl;
import be.imgn.ecs.benchmarks.components.$SpotFields$$Impl;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.Stamps;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.Table;
import java.util.Arrays;

/// The hand-written loops of `ChangeDetectionBenchmark`, over the tables the engine matches to them: the generated
/// component views of each shape, or the columns indexed directly, with the same comparisons, stamps and filters
/// written by hand. They take their start and window from the engine's counter, as the systems do.
final class Loops {

    private Loops() {}

    private static int[] stamps(Table table, int component) {
        var stamps = table.changedStamps(component);
        if (stamps == null) {
            throw new IllegalStateException("Component " + component + " is not tracked");
        }
        return stamps;
    }

    private static int[] added(Table table, int component) {
        var stamps = table.addedStamps(component);
        if (stamps == null) {
            throw new IllegalStateException("Component " + component + " is not tracked");
        }
        return stamps;
    }

    /// The tracked writer, in the accessor shape: each row's `Spot` saved before the call and compared after it.
    static final class TrackedAccessor extends GeneratedSystem {
        private final int spot;
        private final int drift;
        private final $Spot$$Impl c0 = new $Spot$$Impl();
        private final $Drift$$Impl c1 = new $Drift$$Impl();

        TrackedAccessor(SystemInfo info, int spot, int drift) {
            super(info, Harness.NO_HOST);
            this.spot = spot;
            this.drift = drift;
        }

        @Override
        public void run(float delta) {
            int start = begin();
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                var first = table.column(spot);
                var x = table.floats(first);
                var y = table.floats(first + 1);
                var changed = stamps(table, spot);
                c0.$attach(table, first);
                c1.$attach(table, table.column(drift));
                var touched = false;
                for (int row = 0; row < n; row++) {
                    c0.$row(row);
                    c1.$row(row);
                    var oldX = x[row];
                    var oldY = y[row];
                    ChangeHost.move(c0, c1, delta);
                    if (Float.floatToRawIntBits(x[row]) != Float.floatToRawIntBits(oldX)
                            || Float.floatToRawIntBits(y[row]) != Float.floatToRawIntBits(oldY)) {
                        changed[row] = start;
                        touched = true;
                    }
                }
                if (touched) {
                    table.raiseLatestStamp(spot, start);
                }
            }
        }
    }

    /// The tracked writer, in the field shape: the fields compared with the row before they are written back.
    static final class TrackedField extends GeneratedSystem {
        private final int spot;
        private final int drift;
        private final $SpotFields$$Impl c0 = new $SpotFields$$Impl();
        private final $DriftFields$$Impl c1 = new $DriftFields$$Impl();

        TrackedField(SystemInfo info, int spot, int drift) {
            super(info, Harness.NO_HOST);
            this.spot = spot;
            this.drift = drift;
        }

        @Override
        public void run(float delta) {
            int start = begin();
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                var changed = stamps(table, spot);
                c0.$attach(table, table.column(spot));
                c1.$attach(table, table.column(drift));
                var touched = false;
                for (int row = 0; row < n; row++) {
                    c0.$row(row);
                    c1.$row(row);
                    c0.$load();
                    c1.$load();
                    ChangeHost.move(c0, c1, delta);
                    if (c0.$storeChanged()) {
                        changed[row] = start;
                        touched = true;
                    }
                }
                if (touched) {
                    table.raiseLatestStamp(spot, start);
                }
            }
        }
    }

    /// The tracked writer, indexing the accessor shape's columns directly.
    static final class TrackedIdiomatic extends GeneratedSystem {
        private final int spot;
        private final int drift;

        TrackedIdiomatic(SystemInfo info, int spot, int drift) {
            super(info, Harness.NO_HOST);
            this.spot = spot;
            this.drift = drift;
        }

        @Override
        public void run(float delta) {
            int start = begin();
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                var p = table.column(spot);
                var v = table.column(drift);
                var x = table.floats(p);
                var y = table.floats(p + 1);
                var dx = table.floats(v);
                var dy = table.floats(v + 1);
                var changed = stamps(table, spot);
                var touched = false;
                for (int row = 0; row < n; row++) {
                    var newX = x[row] + dx[row] * delta;
                    var newY = y[row] + dy[row] * delta;
                    if (Float.floatToRawIntBits(newX) != Float.floatToRawIntBits(x[row])
                            || Float.floatToRawIntBits(newY) != Float.floatToRawIntBits(y[row])) {
                        x[row] = newX;
                        y[row] = newY;
                        changed[row] = start;
                        touched = true;
                    }
                }
                if (touched) {
                    table.raiseLatestStamp(spot, start);
                }
            }
        }
    }

    /// The untracked writer, in the accessor shape.
    static final class UntrackedAccessor extends GeneratedSystem {
        private final int glide;
        private final int drift;
        private final $Glide$$Impl c0 = new $Glide$$Impl();
        private final $Drift$$Impl c1 = new $Drift$$Impl();

        UntrackedAccessor(SystemInfo info, int glide, int drift) {
            super(info, Harness.NO_HOST);
            this.glide = glide;
            this.drift = drift;
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.$attach(table, table.column(glide));
                c1.$attach(table, table.column(drift));
                for (int row = 0; row < n; row++) {
                    c0.$row(row);
                    c1.$row(row);
                    c0.x(c0.x() + c1.dx() * delta);
                    c0.y(c0.y() + c1.dy() * delta);
                }
            }
        }
    }

    /// The untracked writer, in the field shape.
    static final class UntrackedField extends GeneratedSystem {
        private final int glide;
        private final int drift;
        private final $GlideFields$$Impl c0 = new $GlideFields$$Impl();
        private final $DriftFields$$Impl c1 = new $DriftFields$$Impl();

        UntrackedField(SystemInfo info, int glide, int drift) {
            super(info, Harness.NO_HOST);
            this.glide = glide;
            this.drift = drift;
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.$attach(table, table.column(glide));
                c1.$attach(table, table.column(drift));
                for (int row = 0; row < n; row++) {
                    c0.$row(row);
                    c1.$row(row);
                    c0.$load();
                    c1.$load();
                    c0.x += c1.dx * delta;
                    c0.y += c1.dy * delta;
                    c0.$store();
                }
            }
        }
    }

    /// The untracked writer, indexing the accessor shape's columns directly.
    static final class UntrackedIdiomatic extends GeneratedSystem {
        private final int glide;
        private final int drift;

        UntrackedIdiomatic(SystemInfo info, int glide, int drift) {
            super(info, Harness.NO_HOST);
            this.glide = glide;
            this.drift = drift;
        }

        @Override
        public void run(float delta) {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                var p = table.column(glide);
                var v = table.column(drift);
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

    /// A reader of the `Spot` rows whose `changed` (or, with a `filter` tag, `filter`'s `added`) stamps fall in its
    /// window, skipping the tables whose latest stamp is older, in the accessor shape.
    static final class FilteredAccessor extends GeneratedSystem {
        private final ChangeHost host;
        private final int spot;
        private final int filter;
        private final boolean added;
        private final $Spot$$Impl c0 = new $Spot$$Impl();

        FilteredAccessor(SystemInfo info, ChangeHost host, int spot, int filter, boolean added) {
            super(info, host);
            this.host = host;
            this.spot = spot;
            this.filter = filter;
            this.added = added;
        }

        @Override
        public void run(float delta) {
            int start = begin();
            int since = since();
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0 || !Stamps.newer(table.latestStamp(filter), since)) {
                    continue;
                }
                c0.$attach(table, table.column(spot));
                var stamps = added ? added(table, filter) : stamps(table, filter);
                for (int row = 0; row < n; row++) {
                    if (Stamps.within(stamps[row], since, start)) {
                        c0.$row(row);
                        host.readChanged(c0);
                    }
                }
            }
        }
    }

    /// The filtered reader, in the field shape.
    static final class FilteredField extends GeneratedSystem {
        private final ChangeHost host;
        private final int spot;
        private final int filter;
        private final boolean added;
        private final $SpotFields$$Impl c0 = new $SpotFields$$Impl();

        FilteredField(SystemInfo info, ChangeHost host, int spot, int filter, boolean added) {
            super(info, host);
            this.host = host;
            this.spot = spot;
            this.filter = filter;
            this.added = added;
        }

        @Override
        public void run(float delta) {
            int start = begin();
            int since = since();
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0 || !Stamps.newer(table.latestStamp(filter), since)) {
                    continue;
                }
                c0.$attach(table, table.column(spot));
                var stamps = added ? added(table, filter) : stamps(table, filter);
                for (int row = 0; row < n; row++) {
                    if (Stamps.within(stamps[row], since, start)) {
                        c0.$row(row);
                        c0.$load();
                        host.readChangedFields(c0);
                    }
                }
            }
        }
    }

    /// The filtered reader, indexing the accessor shape's column directly; also the query baseline, whose reads by
    /// cursor and store the generated query makes per matching row.
    static final class FilteredIdiomatic extends GeneratedSystem {
        private final ChangeHost host;
        private final int spot;
        private final int filter;
        private final boolean added;

        FilteredIdiomatic(SystemInfo info, ChangeHost host, int spot, int filter, boolean added) {
            super(info, host);
            this.host = host;
            this.spot = spot;
            this.filter = filter;
            this.added = added;
        }

        @Override
        public void run(float delta) {
            int start = begin();
            int since = since();
            var sum = 0.0;
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0 || !Stamps.newer(table.latestStamp(filter), since)) {
                    continue;
                }
                var x = table.floats(table.column(spot));
                var stamps = added ? added(table, filter) : stamps(table, filter);
                for (int row = 0; row < n; row++) {
                    if (Stamps.within(stamps[row], since, start)) {
                        sum += x[row];
                    }
                }
            }
            host.add(sum);
        }
    }

    /// The store writer: each entity's record looked up by hand (its table and row, recorded at the first run,
    /// since no structural change happens), the value compared with the row, written and stamped.
    static final class StoreWriter extends GeneratedSystem {
        private final ChangeHost host;
        private final int vitality;
        private final boolean fields;
        private Table[] tableOf = new Table[0];
        private int[] rowOf = new int[0];

        StoreWriter(SystemInfo info, ChangeHost host, int vitality, boolean fields) {
            super(info, host);
            this.host = host;
            this.vitality = vitality;
            this.fields = fields;
        }

        @Override
        public void run(float delta) {
            int start = begin();
            var entities = host.entities(fields);
            if (tableOf.length != entities.length) {
                locate(entities);
            }
            var points = host.nextPoints();
            for (var i = 0; i < entities.length; i++) {
                var table = tableOf[i];
                var row = rowOf[i];
                var column = table.ints(table.column(vitality));
                if (column[row] != points) {
                    column[row] = points;
                    stamps(table, vitality)[row] = start;
                    table.raiseLatestStamp(vitality, start);
                }
            }
        }

        private void locate(long[] entities) {
            var highest = 0;
            for (var entity : entities) {
                highest = Math.max(highest, (int) entity);
            }
            var position = new int[highest + 1];
            Arrays.fill(position, -1);
            for (var i = 0; i < entities.length; i++) {
                position[(int) entities[i]] = i;
            }
            tableOf = new Table[entities.length];
            rowOf = new int[entities.length];
            for (int t = 0; t < tableCount; t++) {
                var table = tables[t];
                var rows = table.entities();
                for (int row = 0; row < table.size(); row++) {
                    var index = (int) rows[row];
                    if (index < position.length && position[index] >= 0) {
                        tableOf[position[index]] = table;
                        rowOf[position[index]] = row;
                    }
                }
            }
        }
    }
}
