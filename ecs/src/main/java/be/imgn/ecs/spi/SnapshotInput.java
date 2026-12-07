package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.SnapshotFormatException;
import java.io.DataInput;
import java.io.IOException;
import org.jspecify.annotations.Nullable;

/// The input of a snapshot load, handed to [ComponentDescriptor#readColumns]: the stream, a string scratch buffer
/// and the enum constants of the component being read, matched by name.
///
/// The engine creates one per world and reuses it for every load; its scratch buffer keeps its capacity until
/// `World.trim()`. The methods documented as engine-only are public for the runtime alone.
///
/// @since 0.1.0
public final class SnapshotInput {

    private static final int INITIAL_SCRATCH = 16;
    private static final char[] NO_CHARS = {};

    private @Nullable DataInput data;
    private char[] scratch = NO_CHARS;
    private String component = "";
    private String @Nullable [] columnNames;
    private @Nullable Enum<?> @Nullable [] @Nullable [] constants;
    private String @Nullable [] @Nullable [] names;

    /// Creates an input with no load in progress; engine-only.
    ///
    /// @since 0.1.0
    public SnapshotInput() {}

    /// Returns the stream of the load in progress.
    ///
    /// @return the stream
    /// @throws IllegalStateException if no load is in progress
    /// @since 0.1.0
    public DataInput data() {
        var data = this.data;
        if (data == null) {
            throw new IllegalStateException("No snapshot load is in progress");
        }
        return data;
    }

    /// Reads a string: an `int` code-unit count, `-1` for `null`, then the code units, through the scratch buffer,
    /// which grows by doubling as code units arrive and keeps its capacity.
    ///
    /// @return the string, or `null`
    /// @throws SnapshotFormatException if the count is below `-1`
    /// @throws IOException if the stream fails or ends
    /// @throws IllegalStateException if no load is in progress
    /// @since 0.1.0
    public @Nullable String readString() throws IOException {
        var data = data();
        var count = data.readInt();
        if (count == -1) {
            return null;
        }
        if (count < -1) {
            throw new SnapshotFormatException("Invalid string length " + count);
        }
        var chars = scratch;
        for (var i = 0; i < count; i++) {
            if (i == chars.length) {
                chars = grow(chars, count);
            }
            chars[i] = data.readChar();
        }
        scratch = chars;
        return new String(chars, 0, count);
    }

    // Doubles the buffer, without going past the count, so a corrupt count fails at the end of the stream rather
    // than with an allocation of its size.
    private static char[] grow(char[] chars, int count) {
        var capacity = (int) Math.min(count, Math.max(INITIAL_SCRATCH, 2L * chars.length));
        var grown = new char[capacity];
        System.arraycopy(chars, 0, grown, 0, chars.length);
        return grown;
    }

    /// Reads an enum value of the component being read: an `int` index into the snapshot's constant names of that
    /// column, `-1` for `null`, matched by name to this world's constant.
    ///
    /// @param column the column's index among the component's columns in layout order, `transient` ones counted
    /// @return the constant, or `null`
    /// @throws SnapshotFormatException naming the component, the column and the constant if the index is
    /// outside the snapshot's names, or if the constant no longer exists
    /// @throws IOException if the stream fails or ends
    /// @throws IllegalStateException if no load is in progress
    /// @throws IllegalArgumentException if `column` is not an enum column of the component being read
    /// @since 0.1.0
    public @Nullable Enum<?> readEnum(int column) throws IOException {
        var index = data().readInt();
        if (index == -1) {
            return null;
        }
        var constants = this.constants;
        var names = this.names;
        if (constants == null
                || names == null
                || column < 0
                || column >= constants.length
                || constants[column] == null
                || names[column] == null) {
            throw new IllegalArgumentException("Not an enum column of " + component + ": " + column);
        }
        var columnConstants = requireNonNull(constants[column]);
        var columnNames = requireNonNull(names[column]);
        if (index < -1 || index >= columnNames.length) {
            throw new SnapshotFormatException("Component " + component + ", column " + columnName(column)
                    + ": constant index " + index + " is outside the snapshot's " + columnNames.length
                    + " constants");
        }
        var constant = columnConstants[index];
        if (constant == null) {
            throw new SnapshotFormatException("Component " + component + ", column " + columnName(column)
                    + ": constant " + columnNames[index] + " no longer exists");
        }
        return constant;
    }

    private String columnName(int column) {
        var columnNames = this.columnNames;
        var name = columnNames == null ? null : columnNames[column];
        return name == null ? String.valueOf(column) : name;
    }

    /// Starts a load; engine-only.
    ///
    /// @param data the stream of the load
    /// @since 0.1.0
    public void begin(DataInput data) {
        this.data = requireNonNull(data, "data");
    }

    /// Sets the component being read; engine-only. Each array is indexed by the component's column in layout order.
    ///
    /// @param component the component's binary name
    /// @param columnNames the name of each column, for messages, or `null`
    /// @param constants per enum column, this world's constant for each of the snapshot's names, `null` where gone
    /// @param names per enum column, the snapshot's constant names in ordinal order
    /// @since 0.1.0
    public void component(
            String component,
            String @Nullable [] columnNames,
            @Nullable Enum<?> @Nullable [] @Nullable [] constants,
            String @Nullable [] @Nullable [] names) {
        this.component = requireNonNull(component, "component");
        this.columnNames = columnNames;
        this.constants = constants;
        this.names = names;
    }

    /// Ends a load; engine-only. The scratch buffer keeps its capacity.
    ///
    /// @since 0.1.0
    public void end() {
        data = null;
        component = "";
        columnNames = null;
        constants = null;
        names = null;
    }

    /// Releases the scratch buffer; engine-only.
    ///
    /// @since 0.1.0
    public void trim() {
        scratch = NO_CHARS;
    }

    /// Returns the length of the scratch buffer; for tests.
    ///
    /// @return the scratch buffer's length
    /// @since 0.1.0
    public int scratchCapacity() {
        return scratch.length;
    }
}
