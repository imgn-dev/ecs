package be.imgn.ecs.benchmarks.values;

import be.imgn.ecs.benchmarks.components.$Position$$Impl;
import be.imgn.ecs.benchmarks.components.$PositionFields$$Impl;
import be.imgn.ecs.benchmarks.components.$Previous$$Impl;
import be.imgn.ecs.benchmarks.components.$PreviousFields$$Impl;
import be.imgn.ecs.benchmarks.components.$Sprite$$Impl;
import be.imgn.ecs.benchmarks.components.$SpriteFields$$Impl;
import be.imgn.ecs.benchmarks.components.$Visible$$Impl;
import be.imgn.ecs.benchmarks.components.$VisibleFields$$Impl;
import be.imgn.ecs.spi.FloatValue;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.ObjectValue;
import be.imgn.ecs.spi.SystemInfo;
import org.jspecify.annotations.Nullable;

/// The hand-written loops of the milestone 6 benchmarks: once per run, the provider computation storing its result
/// into a final holder, then the consumer's loop of each shape (the generated component views, attached per table and
/// placed per row), or the idiomatic loop indexing the columns directly, reading the value from the holder once.
final class Loops {

    private Loops() {}

    // The camera read from the holder, checked once per run unless the consumer is @Nullable.
    private static @Nullable Camera camera(ObjectValue<Camera> holder, boolean nullable) {
        var camera = holder.get();
        if (!nullable && camera == null) {
            throw new IllegalStateException("No camera provided");
        }
        return camera;
    }

    /// `ProvidedValueBenchmark`'s accessor-shape baseline.
    static final class AlphaAccessor extends GeneratedSystem {
        private final AlphaHost host;
        private final int sprite;
        private final int position;
        private final int previous;
        private final FloatValue holder = new FloatValue();
        private final $Sprite$$Impl c0 = new $Sprite$$Impl();
        private final $Position$$Impl c1 = new $Position$$Impl();
        private final $Previous$$Impl c2 = new $Previous$$Impl();

        AlphaAccessor(SystemInfo info, AlphaHost host, int sprite, int position, int previous) {
            super(info, host);
            this.host = host;
            this.sprite = sprite;
            this.position = position;
            this.previous = previous;
        }

        @Override
        public void run(float delta) {
            holder.set(host.alpha());
            var alpha = holder.get();
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.$attach(table, table.column(sprite));
                c1.$attach(table, table.column(position));
                c2.$attach(table, table.column(previous));
                for (int row = 0; row < n; row++) {
                    c0.$row(row);
                    c1.$row(row);
                    c2.$row(row);
                    host.draw(c0, c1, c2, alpha);
                }
            }
        }
    }

    /// `ProvidedValueBenchmark`'s field-shape baseline.
    static final class AlphaField extends GeneratedSystem {
        private final AlphaHost host;
        private final int sprite;
        private final int position;
        private final int previous;
        private final FloatValue holder = new FloatValue();
        private final $SpriteFields$$Impl c0 = new $SpriteFields$$Impl();
        private final $PositionFields$$Impl c1 = new $PositionFields$$Impl();
        private final $PreviousFields$$Impl c2 = new $PreviousFields$$Impl();

        AlphaField(SystemInfo info, AlphaHost host, int sprite, int position, int previous) {
            super(info, host);
            this.host = host;
            this.sprite = sprite;
            this.position = position;
            this.previous = previous;
        }

        @Override
        public void run(float delta) {
            holder.set(host.alpha());
            var alpha = holder.get();
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.$attach(table, table.column(sprite));
                c1.$attach(table, table.column(position));
                c2.$attach(table, table.column(previous));
                for (int row = 0; row < n; row++) {
                    c0.$row(row);
                    c1.$row(row);
                    c2.$row(row);
                    c0.$load();
                    c1.$load();
                    c2.$load();
                    host.drawFields(c0, c1, c2, alpha);
                    c0.$store();
                }
            }
        }
    }

    /// `ProvidedValueBenchmark`'s idiomatic baseline, over the accessor shape's columns.
    static final class AlphaIdiomatic extends GeneratedSystem {
        private final AlphaHost host;
        private final int sprite;
        private final int position;
        private final int previous;
        private final FloatValue holder = new FloatValue();

        AlphaIdiomatic(SystemInfo info, AlphaHost host, int sprite, int position, int previous) {
            super(info, host);
            this.host = host;
            this.sprite = sprite;
            this.position = position;
            this.previous = previous;
        }

        @Override
        public void run(float delta) {
            holder.set(host.alpha());
            var alpha = holder.get();
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                var s = table.column(sprite);
                var p = table.column(position);
                var q = table.column(previous);
                var sx = table.floats(s);
                var sy = table.floats(s + 1);
                var px = table.floats(p);
                var py = table.floats(p + 1);
                var qx = table.floats(q);
                var qy = table.floats(q + 1);
                for (int row = 0; row < n; row++) {
                    sx[row] = qx[row] + (px[row] - qx[row]) * alpha;
                    sy[row] = qy[row] + (py[row] - qy[row]) * alpha;
                }
            }
        }
    }

    /// `ObjectValueBenchmark`'s accessor-shape baseline, non-`@Nullable` (the null check once per run) or
    /// `@Nullable`.
    static final class CameraAccessor extends GeneratedSystem {
        private final CameraHost host;
        private final boolean nullable;
        private final int visible;
        private final int position;
        private final ObjectValue<Camera> holder = new ObjectValue<>();
        private final $Visible$$Impl c0 = new $Visible$$Impl();
        private final $Position$$Impl c1 = new $Position$$Impl();

        CameraAccessor(SystemInfo info, CameraHost host, boolean nullable, int visible, int position) {
            super(info, host);
            this.host = host;
            this.nullable = nullable;
            this.visible = visible;
            this.position = position;
        }

        @Override
        public void run(float delta) {
            holder.set(nullable ? host.nullableAccessorCamera() : host.accessorCamera());
            var camera = camera(holder, nullable);
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.$attach(table, table.column(visible));
                c1.$attach(table, table.column(position));
                for (int row = 0; row < n; row++) {
                    c0.$row(row);
                    c1.$row(row);
                    host.cullNullable(c0, c1, camera);
                }
            }
        }
    }

    /// `ObjectValueBenchmark`'s field-shape baseline.
    static final class CameraField extends GeneratedSystem {
        private final CameraHost host;
        private final boolean nullable;
        private final int visible;
        private final int position;
        private final ObjectValue<Camera> holder = new ObjectValue<>();
        private final $VisibleFields$$Impl c0 = new $VisibleFields$$Impl();
        private final $PositionFields$$Impl c1 = new $PositionFields$$Impl();

        CameraField(SystemInfo info, CameraHost host, boolean nullable, int visible, int position) {
            super(info, host);
            this.host = host;
            this.nullable = nullable;
            this.visible = visible;
            this.position = position;
        }

        @Override
        public void run(float delta) {
            holder.set(nullable ? host.nullableFieldCamera() : host.fieldCamera());
            var camera = camera(holder, nullable);
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                c0.$attach(table, table.column(visible));
                c1.$attach(table, table.column(position));
                for (int row = 0; row < n; row++) {
                    c0.$row(row);
                    c1.$row(row);
                    c0.$load();
                    c1.$load();
                    host.cullNullableFields(c0, c1, camera);
                    c0.$store();
                }
            }
        }
    }

    /// `ObjectValueBenchmark`'s idiomatic baseline, over the accessor shape's columns.
    static final class CameraIdiomatic extends GeneratedSystem {
        private final CameraHost host;
        private final boolean nullable;
        private final int visible;
        private final int position;
        private final ObjectValue<Camera> holder = new ObjectValue<>();

        CameraIdiomatic(SystemInfo info, CameraHost host, boolean nullable, int visible, int position) {
            super(info, host);
            this.host = host;
            this.nullable = nullable;
            this.visible = visible;
            this.position = position;
        }

        @Override
        public void run(float delta) {
            holder.set(nullable ? host.nullableAccessorCamera() : host.accessorCamera());
            var camera = camera(holder, nullable);
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                var v = table.booleans(table.column(visible));
                var x = table.floats(table.column(position));
                for (int row = 0; row < n; row++) {
                    v[row] = CameraHost.inView(x[row], camera);
                }
            }
        }
    }
}
