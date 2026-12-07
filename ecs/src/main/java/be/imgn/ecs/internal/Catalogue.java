package be.imgn.ecs.internal;

import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.FieldKind;
import be.imgn.ecs.spi.SerializedField;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import org.jspecify.annotations.Nullable;

/// The serialized components of a world, in component id order, as snapshots list them: built once with the world,
/// with each enum column's constants held, so writing calls no `values()`.
///
/// Building it checks each serialized descriptor's columns against its layout, so a descriptor whose catalogue does
/// not describe its columns fails the world rather than corrupting a snapshot.
final class Catalogue {

    private static final Enum<?>[] NO_CONSTANTS = {};

    // Indexed by catalogue position.
    private final int[] ids;
    private final String[] names;
    private final SerializedField[][] fields;
    // Indexed by component id.
    private final int[] positions;
    private final @Nullable String[][] columnNames;
    private final Enum<?>[][] @Nullable [] constants;

    private Catalogue(
            int[] ids,
            String[] names,
            SerializedField[][] fields,
            int[] positions,
            @Nullable String[][] columnNames,
            Enum<?>[][] @Nullable [] constants) {
        this.ids = ids;
        this.names = names;
        this.fields = fields;
        this.positions = positions;
        this.columnNames = columnNames;
        this.constants = constants;
    }

    /// Builds the catalogue of a world's descriptors, indexed by component id.
    ///
    /// @throws IllegalArgumentException naming the component if a serialized column is out of range, out of
    /// layout order, of another kind than its column, an entity reference on a column that is not one or the
    /// reverse, or an enum column whose constants are not of its enum type
    static Catalogue of(ComponentDescriptor[] descriptors) {
        var positions = new int[descriptors.length];
        Arrays.fill(positions, -1);
        @Nullable String[][] columnNames = new String[descriptors.length][];
        Enum<?>[][] @Nullable [] constants = new Enum<?>[descriptors.length][][];
        var count = 0;
        for (var id = 0; id < descriptors.length; id++) {
            var descriptor = descriptors[id];
            columnNames[id] = new String[descriptor.columnCount()];
            constants[id] = new Enum<?>[descriptor.columnCount()][];
            if (descriptor.serialized()) {
                positions[id] = count++;
                check(descriptor, columnNames[id], constants[id]);
            }
        }
        var ids = new int[count];
        var names = new String[count];
        var fields = new SerializedField[count][];
        for (var id = 0; id < descriptors.length; id++) {
            var position = positions[id];
            if (position >= 0) {
                ids[position] = id;
                names[position] = descriptors[id].type().getName();
                fields[position] = descriptors[id].serializedFields().toArray(SerializedField[]::new);
            }
        }
        return new Catalogue(ids, names, fields, positions, columnNames, constants);
    }

    private static void check(
            ComponentDescriptor descriptor, @Nullable String[] columnNames, Enum<?>[] @Nullable [] constants) {
        var name = descriptor.type().getName();
        List<SerializedField> serialized = descriptor.serializedFields();
        var names = new HashSet<String>();
        var previous = -1;
        for (var field : serialized) {
            var column = field.column();
            if (column <= previous || column >= descriptor.columnCount()) {
                throw new IllegalArgumentException("The descriptor of " + name + " lists serialized column "
                        + field.name() + " at " + column + ", out of range or out of layout order");
            }
            previous = column;
            if (field.kind().columnKind() != descriptor.kind(column)
                    || (field.kind() == FieldKind.ENTITY_REF) != descriptor.entityRef(column)) {
                throw new IllegalArgumentException("The descriptor of " + name + " lists serialized column "
                        + field.name() + " as " + field.kind() + ", which does not match its column");
            }
            if (field.kind() == FieldKind.STRING || field.kind() == FieldKind.ENUM) {
                var element =
                        descriptor.newReferenceColumn(column, 0).getClass().getComponentType();
                if ((field.kind() == FieldKind.STRING) != (element == String.class)) {
                    throw new IllegalArgumentException("The descriptor of " + name + " lists serialized column "
                            + field.name() + " as " + field.kind() + ", but its column holds " + element.getName());
                }
            }
            if (!names.add(field.name())) {
                throw new IllegalArgumentException(
                        "The descriptor of " + name + " lists serialized column " + field.name() + " twice");
            }
            columnNames[column] = field.name();
            if (field.kind() == FieldKind.ENUM) {
                var values = descriptor.enumConstants(column);
                var type = values.getClass().getComponentType().getName();
                if (!type.equals(field.enumType())) {
                    throw new IllegalArgumentException("The descriptor of " + name + " gives constants of " + type
                            + " for enum column " + field.name() + " of type " + field.enumType());
                }
                constants[column] = values;
            }
        }
    }

    /// Returns the number of serialized components.
    int size() {
        return ids.length;
    }

    /// Returns the component id at a catalogue position.
    int id(int position) {
        return ids[position];
    }

    /// Returns the binary name of the component at a catalogue position.
    String name(int position) {
        return names[position];
    }

    /// Returns the serialized columns of the component at a catalogue position; the caller must not modify the
    /// array.
    SerializedField[] fields(int position) {
        return fields[position];
    }

    /// Returns a component's catalogue position, or `-1` if it is not serialized.
    int position(int componentId) {
        return positions[componentId];
    }

    /// Returns a component's column names indexed by column, `null` for a `transient` column; the caller must not
    /// modify the array.
    @Nullable
    String[] columnNames(int componentId) {
        return columnNames[componentId];
    }

    /// Returns the constants of a serialized enum column of a component, or an empty array for another column.
    Enum<?>[] constants(int componentId, int column) {
        var values = constants[componentId][column];
        return values == null ? NO_CONSTANTS : values;
    }
}
