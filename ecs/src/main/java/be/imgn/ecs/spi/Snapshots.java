package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

import java.io.DataOutput;
import java.io.IOException;
import java.util.IdentityHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/// The writing helpers of the generated codecs: strings and enum values as snapshots store them.
///
/// @since 0.1.0
public final class Snapshots {

    // Per enum class, each constant's position in declaration order, computed once.
    private static final ClassValue<Map<Enum<?>, Integer>> POSITIONS = new ClassValue<>() {
        @Override
        protected Map<Enum<?>, Integer> computeValue(Class<?> type) {
            var positions = new IdentityHashMap<Enum<?>, Integer>();
            var constants = requireNonNull(type.getEnumConstants(), "not an enum");
            for (var position = 0; position < constants.length; position++) {
                positions.put((Enum<?>) constants[position], position);
            }
            return positions;
        }
    };

    private Snapshots() {}

    /// Writes a string: `-1` for `null`, else its UTF-16 code-unit count, then the code units. Every string
    /// round-trips, unpaired surrogates included, and nothing is allocated.
    ///
    /// @param out the stream
    /// @param value the string, or `null`
    /// @throws IOException if the stream fails
    /// @since 0.1.0
    public static void writeString(DataOutput out, @Nullable String value) throws IOException {
        if (value == null) {
            out.writeInt(-1);
            return;
        }
        out.writeInt(value.length());
        out.writeChars(value);
    }

    /// Writes an enum value: `-1` for `null`, else its position in declaration order, the index of its name in the
    /// snapshot's catalogue. Nothing is allocated once the enum's first value was written.
    ///
    /// @param out the stream
    /// @param value the constant, or `null`
    /// @throws IOException if the stream fails
    /// @since 0.1.0
    public static void writeEnum(DataOutput out, @Nullable Enum<?> value) throws IOException {
        if (value == null) {
            out.writeInt(-1);
            return;
        }
        out.writeInt(requireNonNull(POSITIONS.get(value.getDeclaringClass()).get(value)));
    }
}
