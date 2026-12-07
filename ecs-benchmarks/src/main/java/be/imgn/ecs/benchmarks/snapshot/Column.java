package be.imgn.ecs.benchmarks.snapshot;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/// A data column of [HandCodec]: an array of one kind, written and read with the calls the generated codecs make.
sealed interface Column {

    /// Writes the column's rows.
    ///
    /// @param out the stream
    /// @throws IOException if the stream fails
    void write(DataOutput out) throws IOException;

    /// Reads the column's rows.
    ///
    /// @param in the stream
    /// @param scratch a buffer for string columns
    /// @throws IOException if the stream fails
    void read(DataInput in, Scratch scratch) throws IOException;

    /// Returns a hash of the column's values.
    ///
    /// @return the hash
    int digest();

    /// Creates a column of a kind.
    ///
    /// @param code the kind's code in the format
    /// @param rows the rows
    /// @return the column
    /// @throws IOException if the kind is not one the benchmark's tables hold
    static Column of(int code, int rows) throws IOException {
        return switch (code) {
            case HandCodec.INT -> new Ints(new int[rows]);
            case HandCodec.LONG, HandCodec.ENTITY_REF -> new Longs(new long[rows]);
            case HandCodec.FLOAT -> new Floats(new float[rows]);
            case HandCodec.STRING -> new Strings(new String[rows]);
            default -> throw new IOException("Column kind " + code + " is not part of the benchmark");
        };
    }

    /// A reusable buffer for the code units of strings.
    final class Scratch {
        private static final int INITIAL = 64;

        private char[] chars = new char[INITIAL];

        String read(DataInput in) throws IOException {
            var length = in.readInt();
            if (length < 0) {
                return "";
            }
            if (length > chars.length) {
                chars = new char[Math.max(length, chars.length * 2)];
            }
            for (var i = 0; i < length; i++) {
                chars[i] = in.readChar();
            }
            return new String(chars, 0, length);
        }
    }

    /// An `int` column.
    final class Ints implements Column {
        private final int[] values;

        Ints(int[] values) {
            this.values = values;
        }

        @Override
        public void write(DataOutput out) throws IOException {
            for (var value : values) {
                out.writeInt(value);
            }
        }

        @Override
        public void read(DataInput in, Scratch scratch) throws IOException {
            for (var row = 0; row < values.length; row++) {
                values[row] = in.readInt();
            }
        }

        @Override
        public int digest() {
            return Arrays.hashCode(values);
        }
    }

    /// A `long` or entity reference column.
    final class Longs implements Column {
        private final long[] values;

        Longs(long[] values) {
            this.values = values;
        }

        @Override
        public void write(DataOutput out) throws IOException {
            for (var value : values) {
                out.writeLong(value);
            }
        }

        @Override
        public void read(DataInput in, Scratch scratch) throws IOException {
            for (var row = 0; row < values.length; row++) {
                values[row] = in.readLong();
            }
        }

        @Override
        public int digest() {
            return Arrays.hashCode(values);
        }
    }

    /// A `float` column.
    final class Floats implements Column {
        private final float[] values;

        Floats(float[] values) {
            this.values = values;
        }

        @Override
        public void write(DataOutput out) throws IOException {
            for (var value : values) {
                out.writeFloat(value);
            }
        }

        @Override
        public void read(DataInput in, Scratch scratch) throws IOException {
            for (var row = 0; row < values.length; row++) {
                values[row] = in.readFloat();
            }
        }

        @Override
        public int digest() {
            return Arrays.hashCode(values);
        }
    }

    /// A string column: each read creates its strings, as the engine's load does.
    final class Strings implements Column {
        private final String[] values;

        Strings(String[] values) {
            this.values = values;
        }

        @Override
        public void write(DataOutput out) throws IOException {
            for (var value : values) {
                out.writeInt(value.length());
                out.writeChars(value);
            }
        }

        @Override
        public void read(DataInput in, Scratch scratch) throws IOException {
            for (var row = 0; row < values.length; row++) {
                values[row] = scratch.read(in);
            }
        }

        @Override
        public int digest() {
            return Arrays.hashCode(values);
        }
    }
}
