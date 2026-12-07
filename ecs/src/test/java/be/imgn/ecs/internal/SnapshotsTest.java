package be.imgn.ecs.internal;

import static be.imgn.ecs.internal.SnapshotFixtures.cell;
import static be.imgn.ecs.internal.SnapshotFixtures.load;
import static be.imgn.ecs.internal.SnapshotFixtures.snapshot;
import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.SnapshotFormatException;
import be.imgn.ecs.Template;
import be.imgn.ecs.internal.SnapshotFixtures.Bytes;
import be.imgn.ecs.internal.SnapshotFixtures.CellsDescriptor;
import be.imgn.ecs.internal.SnapshotFixtures.Col;
import be.imgn.ecs.internal.SnapshotFixtures.Facing;
import be.imgn.ecs.internal.SnapshotFixtures.Hidden;
import be.imgn.ecs.internal.SnapshotFixtures.Mark;
import be.imgn.ecs.internal.SnapshotFixtures.Other;
import be.imgn.ecs.internal.SnapshotFixtures.Sample;
import be.imgn.ecs.internal.SnapshotFixtures.Tie;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.FieldKind;
import be.imgn.ecs.spi.SerializedField;
import be.imgn.ecs.spi.SnapshotInput;
import be.imgn.ecs.spi.Table;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class SnapshotsTest {

    private static WorldImpl world(ComponentDescriptor... extra) {
        var descriptors = new ArrayList<ComponentDescriptor>(List.of(extra));
        for (var standard : List.of(
                SnapshotFixtures.sampleDescriptor(),
                SnapshotFixtures.markDescriptor(),
                SnapshotFixtures.tieDescriptor(OnTargetDestroyed.NONE),
                SnapshotFixtures.otherDescriptor())) {
            if (Arrays.stream(extra).noneMatch(d -> d.type() == standard.type())) {
                descriptors.add(standard);
            }
        }
        return WorldImplTest.world(descriptors.toArray(ComponentDescriptor[]::new));
    }

    private static int id(WorldImpl world, Class<?> component) {
        return world.componentId(component.getName());
    }

    /// Entities in several tables, one in the root table, a recycled index, a retired one, and two sources of a
    /// relationship in two tables.
    private static List<Long> populate(WorldImpl world) {
        var a = world.create();
        world.add(a, SnapshotFixtures.sample(5, "a", Facing.EAST, 0L));
        var b = world.create();
        world.add(b, SnapshotFixtures.sample(6, null, null, a));
        world.add(b, SnapshotFixtures.other(1, 2));
        var c = world.create();
        world.add(c, Mark.class);
        var d = world.create();
        var churned = world.create();
        world.destroy(churned);
        var e = world.create();
        world.add(e, SnapshotFixtures.other(3, 4));
        world.add(e, Mark.class);
        world.add(b, SnapshotFixtures.tie(a, 3));
        world.add(e, SnapshotFixtures.tie(a, 4));
        var retired = world.create();
        world.records().setGeneration(EntityRecords.index(retired), EntityRecords.MAX_GENERATION);
        world.destroy(world.records().handle(EntityRecords.index(retired)));
        return List.of(a, b, c, d, e);
    }

    @Test
    void aRoundTripIntoAnEmptyWorldKeepsHandlesValuesTablesAndLaterHandles() throws IOException {
        var source = world();
        var handles = populate(source);
        var bytes = snapshot(source);

        var target = world();
        load(target, bytes);

        assertThat(target.entityCount()).isEqualTo(source.entityCount());
        for (var entity : handles) {
            assertThat(target.isAlive(entity)).isTrue();
            for (var component : List.of(Sample.class, Other.class, Mark.class)) {
                assertThat(target.has(entity, component)).isEqualTo(source.has(entity, component));
            }
        }
        var a = handles.get(0);
        var b = handles.get(1);
        assertThat(cell(target, a, Sample.class, "title")).isEqualTo("a");
        assertThat(cell(target, a, Sample.class, "facing")).isEqualTo(Facing.EAST);
        assertThat(cell(target, a, Sample.class, "speed")).isEqualTo(1.5f);
        assertThat(cell(target, b, Sample.class, "title")).isNull();
        assertThat(cell(target, b, Sample.class, "facing")).isNull();
        assertThat(cell(target, b, Sample.class, "owner")).isEqualTo(a);
        assertThat(cell(target, b, Other.class, "b")).isEqualTo(2);
        assertThat(snapshot(target)).isEqualTo(bytes);
        for (var i = 0; i < 3; i++) {
            assertThat(target.create()).isEqualTo(source.create());
        }
    }

    @Test
    void transientColumnsTakeTheirDefaultsInRowsThatHeldOtherValues() throws IOException {
        var source = world();
        for (var points = 1; points <= 3; points++) {
            var entity = source.create();
            source.add(entity, SnapshotFixtures.sample(points, "x" + points, Facing.SOUTH, 0L));
            assertThat(cell(source, entity, Sample.class, "scratch")).isEqualTo(42);
        }
        var bytes = snapshot(source);
        var target = world();
        for (var i = 0; i < 4; i++) {
            target.add(target.create(), SnapshotFixtures.sample(i, "old", Facing.WEST, 0L));
        }
        for (var i = 0; i < 4; i++) {
            target.destroy(target.records().handle(i));
        }

        load(target, bytes);

        // Three rows, so the default is copied into the first and spread over the others.
        assertThat(entities(target, Sample.class)).hasSize(3);
        for (var points = 1; points <= 3; points++) {
            var loaded = byPoints(target, points);
            assertThat(cell(target, loaded, Sample.class, "scratch")).isEqualTo(7);
            assertThat(cell(target, loaded, Sample.class, "title")).isEqualTo("x" + points);
        }
    }

    @Test
    void aLoadIntoANonEmptyWorldRemapsReferencesAndLeavesItsEntities() throws IOException {
        var source = world();
        var a = source.create();
        source.add(a, SnapshotFixtures.sample(1, "a", Facing.NORTH, 0L));
        var stale = source.create();
        source.destroy(stale);
        var b = source.create();
        source.add(b, SnapshotFixtures.sample(2, "b", Facing.NORTH, a));
        var c = source.create();
        source.add(c, SnapshotFixtures.sample(3, "c", Facing.NORTH, stale));
        var bytes = snapshot(source);
        var target = world();
        var resident = target.create();
        target.add(resident, SnapshotFixtures.other(9, 9));

        load(target, bytes);

        assertThat(target.entityCount()).isEqualTo(4);
        assertThat(cell(target, resident, Other.class, "a")).isEqualTo(9);
        var loadedA = byPoints(target, 1);
        assertThat(cell(target, byPoints(target, 2), Sample.class, "owner")).isEqualTo(loadedA);
        assertThat(cell(target, byPoints(target, 3), Sample.class, "owner")).isEqualTo(0L);
        assertThat(loadedA).isNotEqualTo(a);
    }

    @Test
    void anUnserializedComponentIsDroppedAndAnUnknownOneSkipped() throws IOException {
        var source = world(SnapshotFixtures.hiddenDescriptor());
        var entity = source.create();
        var hidden = new Hidden();
        hidden.values()[0] = 3;
        source.add(entity, hidden);
        source.add(entity, SnapshotFixtures.other(5, 6));
        var bytes = snapshot(source);

        var target = world();
        load(target, bytes);
        assertThat(target.has(entity, Other.class)).isTrue();
        assertThat(cell(target, entity, Other.class, "b")).isEqualTo(6);

        var withUnknown = new Bytes()
                .header()
                .ints(2)
                .string("x.Unknown")
                .ints(1)
                .string("s")
                .kind(FieldKind.STRING)
                .string(Other.class.getName())
                .ints(2)
                .string("a")
                .kind(FieldKind.INT)
                .string("b")
                .kind(FieldKind.INT)
                .records(1)
                .ints(1, 2, 0, 1, 1)
                .longs(1L << 32)
                .string("dropped")
                .ints(7, 8)
                .ints(0)
                .done();
        var other = world();
        load(other, withUnknown);
        assertThat(cell(other, 1L << 32, Other.class, "a")).isEqualTo(7);
        assertThat(cell(other, 1L << 32, Other.class, "b")).isEqualTo(8);
    }

    @Test
    void aComponentNowUnserializedIsSkippedWithItsColumns() throws IOException {
        var bytes = new Bytes()
                .header()
                .ints(2)
                .string(Hidden.class.getName())
                .ints(1)
                .string("x")
                .kind(FieldKind.INT)
                .string(Other.class.getName())
                .ints(2)
                .string("a")
                .kind(FieldKind.INT)
                .string("b")
                .kind(FieldKind.INT)
                .records(1)
                .ints(1, 2, 0, 1, 1)
                .longs(1L << 32)
                .ints(99, 7, 8)
                .ints(0)
                .done();
        var target = world(SnapshotFixtures.hiddenDescriptor());

        load(target, bytes);

        assertThat(target.has(1L << 32, Hidden.class)).isFalse();
        assertThat(cell(target, 1L << 32, Other.class, "a")).isEqualTo(7);
    }

    // A one-entity snapshot of Other with the given columns: name, kind and value of each.
    private static byte[] otherSnapshot(Object... columns) throws IOException {
        var bytes = new Bytes().header().ints(1).string(Other.class.getName()).ints(columns.length / 3);
        for (var c = 0; c < columns.length; c += 3) {
            bytes.string((String) columns[c]).kind((FieldKind) columns[c + 1]);
            if (columns[c + 1] == FieldKind.ENUM) {
                bytes.string(Facing.class.getName()).ints(4);
                for (var facing : Facing.values()) {
                    bytes.string(facing.name());
                }
            }
        }
        bytes.records(1).ints(1, 1, 0, 1).longs(1L << 32);
        for (var c = 0; c < columns.length; c += 3) {
            bytes.value((FieldKind) columns[c + 1], columns[c + 2]);
        }
        return bytes.ints(0).done();
    }

    private static WorldImpl otherWorld(Col... columns) {
        return world(new CellsDescriptor(Other.class, Other::new, List.of(columns), true, -1, null));
    }

    @Test
    void anAddedColumnTakesItsDefaultAndARemovedOneIsSkipped() throws IOException {
        var target = otherWorld(Col.of("a", FieldKind.INT, 0), Col.of("b", FieldKind.INT, 11));

        load(target, otherSnapshot("gone", FieldKind.STRING, "x", "a", FieldKind.INT, 5));

        assertThat(cell(target, 1L << 32, Other.class, "a")).isEqualTo(5);
        assertThat(cell(target, 1L << 32, Other.class, "b")).isEqualTo(11);
    }

    static Stream<Arguments> widenings() {
        return Stream.of(
                Arguments.of(FieldKind.BYTE, (byte) -3, FieldKind.SHORT, (short) -3),
                Arguments.of(FieldKind.BYTE, (byte) -3, FieldKind.INT, -3),
                Arguments.of(FieldKind.BYTE, (byte) -3, FieldKind.LONG, -3L),
                Arguments.of(FieldKind.BYTE, (byte) -3, FieldKind.FLOAT, -3f),
                Arguments.of(FieldKind.BYTE, (byte) -3, FieldKind.DOUBLE, -3.0),
                Arguments.of(FieldKind.SHORT, (short) 300, FieldKind.INT, 300),
                Arguments.of(FieldKind.SHORT, (short) 300, FieldKind.LONG, 300L),
                Arguments.of(FieldKind.SHORT, (short) 300, FieldKind.FLOAT, 300f),
                Arguments.of(FieldKind.SHORT, (short) 300, FieldKind.DOUBLE, 300.0),
                Arguments.of(FieldKind.CHAR, 'z', FieldKind.INT, (int) 'z'),
                Arguments.of(FieldKind.CHAR, 'z', FieldKind.LONG, (long) 'z'),
                Arguments.of(FieldKind.CHAR, 'z', FieldKind.FLOAT, (float) 'z'),
                Arguments.of(FieldKind.CHAR, 'z', FieldKind.DOUBLE, (double) 'z'),
                Arguments.of(FieldKind.INT, 70_000, FieldKind.LONG, 70_000L),
                Arguments.of(FieldKind.INT, 70_000, FieldKind.FLOAT, 70_000f),
                Arguments.of(FieldKind.INT, 70_000, FieldKind.DOUBLE, 70_000.0),
                Arguments.of(FieldKind.LONG, 1L << 40, FieldKind.FLOAT, (float) (1L << 40)),
                Arguments.of(FieldKind.LONG, 1L << 40, FieldKind.DOUBLE, (double) (1L << 40)),
                Arguments.of(FieldKind.FLOAT, 2.5f, FieldKind.DOUBLE, 2.5));
    }

    @ParameterizedTest
    @MethodSource("widenings")
    void everyWideningPrimitiveConversionLoads(FieldKind from, Object value, FieldKind to, Object expected)
            throws IOException {
        var target = otherWorld(Col.of("a", to, zero(to)));

        load(target, otherSnapshot("a", from, value));

        assertThat(cell(target, 1L << 32, Other.class, "a")).isEqualTo(expected);
    }

    // Every narrowing primitive conversion of JLS §5.1.3, 22 pairs, generated from the kinds in widening order.
    static Stream<Arguments> narrowings() {
        var kinds = List.of(
                FieldKind.BYTE,
                FieldKind.SHORT,
                FieldKind.CHAR,
                FieldKind.INT,
                FieldKind.LONG,
                FieldKind.FLOAT,
                FieldKind.DOUBLE);
        var values = List.<Object>of((byte) 1, (short) 1, 'a', 1, 1L, 1f, 1.0);
        var pairs = new ArrayList<Arguments>();
        for (var from = 0; from < kinds.size(); from++) {
            for (var to = 0; to < kinds.size(); to++) {
                // Every conversion to an earlier kind, and short to char; byte to char is widening and narrowing
                // (JLS §5.1.4), tested with the rejections.
                var shortToChar = kinds.get(from) == FieldKind.SHORT && kinds.get(to) == FieldKind.CHAR;
                if (to < from || shortToChar) {
                    pairs.add(Arguments.of(kinds.get(from), values.get(from), kinds.get(to)));
                }
            }
        }
        return pairs.stream();
    }

    @Test
    void thereAreTwentyTwoNarrowings() {
        assertThat(narrowings()).hasSize(22);
    }

    @ParameterizedTest
    @MethodSource("narrowings")
    void everyNarrowingPrimitiveConversionFailsBeforeAnyChange(FieldKind from, Object value, FieldKind to)
            throws IOException {
        otherKindChangesFailBeforeAnyChange(from, value, to);
    }

    static Stream<Arguments> rejections() {
        return Stream.of(
                Arguments.of(FieldKind.BYTE, (byte) 1, FieldKind.CHAR),
                Arguments.of(FieldKind.BOOLEAN, true, FieldKind.INT),
                Arguments.of(FieldKind.INT, 1, FieldKind.BOOLEAN),
                Arguments.of(FieldKind.STRING, "NORTH", FieldKind.ENUM),
                Arguments.of(FieldKind.ENUM, Facing.NORTH, FieldKind.STRING),
                Arguments.of(FieldKind.LONG, 1L, FieldKind.ENTITY_REF),
                Arguments.of(FieldKind.ENTITY_REF, 1L, FieldKind.LONG));
    }

    @ParameterizedTest
    @MethodSource("rejections")
    void otherKindChangesFailBeforeAnyChange(FieldKind from, Object value, FieldKind to) throws IOException {
        var target = otherWorld(Col.of("a", to, zero(to)));
        var bytes = otherSnapshot("a", from, value);

        assertThatThrownBy(() -> load(target, bytes))
                .isInstanceOf(SnapshotFormatException.class)
                .hasMessageContaining(Other.class.getName())
                .hasMessageContaining("column a");
        assertThat(target.entityCount()).isZero();
        assertThat(target.tables().count()).isEqualTo(1);
    }

    private static @Nullable Object zero(FieldKind kind) {
        return switch (kind) {
            case BOOLEAN -> false;
            case BYTE -> (byte) 0;
            case SHORT -> (short) 0;
            case CHAR -> (char) 0;
            case INT -> 0;
            case LONG, ENTITY_REF -> 0L;
            case FLOAT -> 0f;
            case DOUBLE -> 0.0;
            case STRING, ENUM -> null;
        };
    }

    private static byte[] enumSnapshotFull(String type, int index, String... constants) throws IOException {
        var bytes = new Bytes()
                .header()
                .ints(1)
                .string(Other.class.getName())
                .ints(1)
                .string("a")
                .kind(FieldKind.ENUM)
                .string(type)
                .ints(constants.length);
        for (var constant : constants) {
            bytes.string(constant);
        }
        return bytes.records(1)
                .ints(1, 1, 0, 1)
                .longs(1L << 32)
                .ints(index)
                .ints(0)
                .done();
    }

    @Test
    void enumValuesAreMatchedByNameWhateverTheOrder() throws IOException {
        var target = otherWorld(Col.of("a", FieldKind.ENUM, Facing.NORTH));

        load(target, enumSnapshotFull(Facing.class.getName(), 2, "WEST", "UP", "SOUTH"));

        assertThat(cell(target, 1L << 32, Other.class, "a")).isEqualTo(Facing.SOUTH);
    }

    @Test
    void aRemovedConstantFailsOnlyWhenARowUsesIt() throws IOException {
        var unused = otherWorld(Col.of("a", FieldKind.ENUM, Facing.NORTH));
        load(unused, enumSnapshotFull(Facing.class.getName(), 0, "EAST", "GONE"));
        assertThat(cell(unused, 1L << 32, Other.class, "a")).isEqualTo(Facing.EAST);

        var used = otherWorld(Col.of("a", FieldKind.ENUM, Facing.NORTH));
        var bytes = enumSnapshotFull(Facing.class.getName(), 1, "EAST", "GONE");
        assertThatThrownBy(() -> load(used, bytes))
                .isInstanceOf(SnapshotFormatException.class)
                .hasMessageContaining("GONE")
                .hasMessageContaining("column a");
        assertThat(used.entityCount()).isZero();
    }

    @Test
    void aRenamedEnumTypeFails() throws IOException {
        var target = otherWorld(Col.of("a", FieldKind.ENUM, Facing.NORTH));
        var bytes = enumSnapshotFull("x.Direction", 0, "NORTH");

        assertThatThrownBy(() -> load(target, bytes))
                .isInstanceOf(SnapshotFormatException.class)
                .hasMessageContaining("enum type changed");
    }

    @Test
    void headersAreChecked() throws IOException {
        var target = world();

        assertThatThrownBy(() -> load(target, new Bytes().ints(1, 1).done()))
                .isInstanceOf(SnapshotFormatException.class)
                .hasMessageContaining("Not a snapshot");
        assertThatThrownBy(() -> load(
                        target,
                        new Bytes().ints(SnapshotWriter.SNAPSHOT_MAGIC, 1).done()))
                .isInstanceOf(SnapshotFormatException.class)
                .hasMessageContaining("format 1");
        assertThatThrownBy(() -> load(target, new Bytes().header().ints(-1).done()))
                .isInstanceOf(SnapshotFormatException.class);
        assertThatThrownBy(() -> load(
                        target,
                        new Bytes().header().ints(0).ints(2, 1, 1, 0, 0, 0, 0).done()))
                .isInstanceOf(SnapshotFormatException.class)
                .hasMessageContaining("neither alive, free nor retired");
    }

    @Test
    void stringsRoundTrip() throws IOException {
        var long70k = "x".repeat(70_000);
        var strings = Arrays.asList(null, "", "😀 smile", "\uD800 unpaired", long70k);
        var source = world();
        for (var i = 0; i < strings.size(); i++) {
            source.add(source.create(), SnapshotFixtures.sample(i, strings.get(i), Facing.NORTH, 0L));
        }
        var target = world();

        load(target, snapshot(source));

        for (var i = 0; i < strings.size(); i++) {
            assertThat(cell(target, byPoints(target, i), Sample.class, "title")).isEqualTo(strings.get(i));
        }
        assertThat(target.reader().input().scratchCapacity()).isGreaterThanOrEqualTo(70_000);
        var bad = otherSnapshot("s", FieldKind.STRING, "x");
        bad[bad.length - 10] = (byte) 0xFF;
        assertThatThrownBy(() -> load(world(), bad))
                .isInstanceOf(SnapshotFormatException.class)
                .hasMessageContaining("string length");
    }

    // A snapshot of entities at the given indices with generation 1, each an Other whose "a" is its index and whose
    // reference "to" is the given handle.
    private static byte[] references(int highWater, int[] indices, long[] to) throws IOException {
        var bytes = new Bytes()
                .header()
                .ints(1)
                .string(Other.class.getName())
                .ints(2)
                .string("a")
                .kind(FieldKind.INT)
                .string("to")
                .kind(FieldKind.ENTITY_REF);
        bytes.ints(highWater);
        for (var i = 0; i < highWater; i++) {
            bytes.ints(1);
        }
        var free = new ArrayList<Integer>();
        for (var i = 0; i < highWater; i++) {
            var index = i;
            if (Arrays.stream(indices).noneMatch(j -> j == index)) {
                free.add(i);
            }
        }
        bytes.ints(free.size());
        for (var index : free) {
            bytes.ints(index);
        }
        bytes.ints(0).ints(1, 1, 0, indices.length);
        for (var index : indices) {
            bytes.longs(1L << 32 | index);
        }
        bytes.ints(indices);
        return bytes.longs(to).ints(0).done();
    }

    private static WorldImpl referenceWorld() {
        return otherWorld(Col.of("a", FieldKind.INT, 0), Col.of("to", FieldKind.ENTITY_REF, 0L));
    }

    @Test
    void theRemapMatchesHandlesExactly() throws IOException {
        var target = referenceWorld();
        target.create();
        load(target, references(8, new int[] {3}, new long[] {0L}));
        var first = byA(target, 3);

        load(target, references(8, new int[] {0, 1, 2, 4}, new long[] {
            1L << 32 | 1, 2L << 32 | 1, 1L << 32 | 6, 1L << 32 | 3
        }));

        assertThat(cell(target, byA(target, 0), Other.class, "to")).isEqualTo(byA(target, 1));
        assertThat(cell(target, byA(target, 1), Other.class, "to")).isEqualTo(0L);
        assertThat(cell(target, byA(target, 2), Other.class, "to")).isEqualTo(0L);
        assertThat(cell(target, byA(target, 4), Other.class, "to")).isEqualTo(0L);
        assertThat(target.isAlive(first)).isTrue();
    }

    @Test
    void aTruncatedStreamLeavesEveryWorldAsItWas() throws IOException {
        var source = world();
        populate(source);
        var bytes = snapshot(source);
        for (var empty : List.of(true, false)) {
            var target = world();
            target.track(id(target, Other.class));
            if (!empty) {
                populate(target);
                target.add(target.create(), SnapshotFixtures.sample(77, "resident", Facing.WEST, 0L));
            }
            var before = state(target);
            for (var length = 0; length < bytes.length; length++) {
                var prefix = Arrays.copyOf(bytes, length);
                assertThatThrownBy(() -> load(target, prefix)).isInstanceOf(EOFException.class);
                assertThat(state(target)).as("truncated at %s", length).isEqualTo(before);
            }
            load(target, bytes);
            assertThat(target.entityCount()).isEqualTo(source.entityCount() * (empty ? 1 : 2) + (empty ? 0 : 1));
        }
    }

    // Everything a failed load must leave as it was: the snapshot bytes (records, free stack, retired indices, tables,
    // link order), the counts, the counter, every walk and the latest stamps of every table holding rows.
    private static List<Object> state(WorldImpl world) {
        var records = world.records();
        var tie = id(world, Tie.class);
        var walksAndStamps = new ArrayList<Object>();
        for (var t = 0; t < world.tables().count(); t++) {
            var table = world.tables().get(t);
            for (var row = 0; row < table.size(); row++) {
                walksAndStamps.add(sources(world, tie, table.entities()[row]));
            }
            for (var id = 0; id < world.componentCount() && table.size() != 0; id++) {
                if (table.tracks(id)) {
                    walksAndStamps.add(table.latestStamp(id));
                }
            }
        }
        return List.of(
                Arrays.toString(snapshot(world)),
                records.alive(),
                records.issued(),
                records.freeCount(),
                world.counter(),
                walksAndStamps);
    }

    @Test
    void aFailedLoadIntoANonEmptyWorldReturnsTheSameHandlesAfterwards() throws IOException {
        var source = world();
        populate(source);
        var bytes = snapshot(source);
        var a = world();
        var b = world();
        for (var w : List.of(a, b)) {
            populate(w);
        }

        assertThatThrownBy(() -> load(a, Arrays.copyOf(bytes, bytes.length - 3)))
                .isInstanceOf(EOFException.class);

        for (var i = 0; i < 5; i++) {
            assertThat(a.create()).isEqualTo(b.create());
        }
    }

    @Test
    void relationshipsLinkAfterTheLoad() throws IOException {
        var source = world();
        var target = source.create();
        var first = source.create();
        source.add(first, SnapshotFixtures.tie(target, 1));
        var second = source.create();
        source.add(second, SnapshotFixtures.tie(target, 2));
        var bytes = snapshot(source);
        var tie = id(source, Tie.class);

        var empty = world();
        load(empty, bytes);
        assertThat(sources(empty, tie, target)).containsExactly(second, first);

        var nonEmpty = world();
        nonEmpty.create();
        load(nonEmpty, bytes);
        var loadedTarget = (Long) requireNonNull(cell(nonEmpty, byWeight(nonEmpty, 1), Tie.class, "target"));
        assertThat(sources(nonEmpty, tie, loadedTarget)).hasSize(2);
    }

    @Test
    void walksKeepTheirOrderAfterChurnAndAcrossTables() throws IOException {
        var source = world();
        var tie = id(source, Tie.class);
        var target = source.create();
        var elsewhere = source.create();
        var ties = new ArrayList<Long>();
        for (var weight = 1; weight <= 6; weight++) {
            var entity = source.create();
            source.add(entity, SnapshotFixtures.tie(target, weight));
            if (weight % 2 == 0) {
                source.add(entity, SnapshotFixtures.other(weight, weight));
            }
            ties.add(entity);
        }
        // A destroy swap-moves the last row of its table into its row; a re-target moves a source to its new head.
        source.destroy(ties.get(0));
        source.add(ties.get(1), SnapshotFixtures.tie(elsewhere, 2));
        source.add(ties.get(1), SnapshotFixtures.tie(target, 2));
        source.add(ties.get(4), SnapshotFixtures.tie(elsewhere, 5));
        source.add(ties.get(4), SnapshotFixtures.tie(target, 5));
        var expected = weights(source, tie, target);
        assertThat(expected).containsExactly(5, 2, 6, 4, 3);
        var bytes = snapshot(source);

        var empty = world();
        load(empty, bytes);
        assertThat(sources(empty, tie, target)).containsExactlyElementsOf(sources(source, tie, target));
        assertThat(snapshot(empty)).isEqualTo(bytes);

        var nonEmpty = world();
        nonEmpty.create();
        load(nonEmpty, bytes);
        var loadedTarget = (Long) requireNonNull(cell(nonEmpty, byWeight(nonEmpty, 2), Tie.class, "target"));
        assertThat(weights(nonEmpty, tie, loadedTarget)).containsExactlyElementsOf(expected);
    }

    private static List<@Nullable Object> weights(WorldImpl world, int tie, long target) {
        var weights = new ArrayList<@Nullable Object>();
        for (var source : sources(world, tie, target)) {
            weights.add(cell(world, source, Tie.class, "weight"));
        }
        return weights;
    }

    @Test
    void theLinkOrderNamesLoadedSourcesHoldingTheRelationship() throws IOException {
        // Two entities in the root table; the link order names one of them as a source of Tie.
        var bytes = new Bytes()
                .header()
                .ints(1)
                .string(Tie.class.getName())
                .ints(2)
                .string("target")
                .kind(FieldKind.ENTITY_REF)
                .string("weight")
                .kind(FieldKind.INT)
                .records(2)
                .ints(1, 0, 2)
                .longs(1L << 32, 1L << 32 | 1)
                .ints(1, 0)
                .longs(1L << 32)
                .done();
        var target = world();

        assertThatThrownBy(() -> load(target, bytes))
                .isInstanceOf(SnapshotFormatException.class)
                .hasMessageContaining("does not hold " + Tie.class.getName());
        assertThat(target.entityCount()).isZero();
    }

    // A catalogue of Other, with its columns a and b.
    private static Bytes otherCatalogue() throws IOException {
        return new Bytes()
                .header()
                .ints(1)
                .string(Other.class.getName())
                .ints(2)
                .string("a")
                .kind(FieldKind.INT)
                .string("b")
                .kind(FieldKind.INT);
    }

    static Stream<Arguments> corruptions() throws IOException {
        return Stream.of(
                Arguments.of(
                        otherCatalogue()
                                .ints(2, 1, 1)
                                .ints(2, 0, 0)
                                .ints(0, 0, 0)
                                .done(),
                        "Entity index 0 is free twice"),
                Arguments.of(
                        otherCatalogue()
                                .ints(1, 1)
                                .ints(0)
                                .ints(1, 0)
                                .ints(0, 0)
                                .done(),
                        "cannot be retired"),
                Arguments.of(
                        otherCatalogue()
                                .ints(1, 1, 0, 0)
                                .ints(1, 0, 1)
                                .longs(2L << 32)
                                .ints(0)
                                .done(),
                        "does not match the snapshot's entity records"),
                Arguments.of(
                        otherCatalogue()
                                .ints(2, 1, 1, 0, 0)
                                .ints(2, 0, 1)
                                .longs(1L << 32)
                                .ints(1, 0, 1)
                                .longs(1L << 32)
                                .ints(1, 2, 0)
                                .done(),
                        "does not match the snapshot's entity records"),
                Arguments.of(
                        new Bytes()
                                .header()
                                .ints(2)
                                .string(Other.class.getName())
                                .ints(0)
                                .string(Other.class.getName())
                                .ints(0)
                                .done(),
                        "is listed twice"),
                Arguments.of(
                        new Bytes()
                                .header()
                                .ints(1)
                                .string(Other.class.getName())
                                .ints(2)
                                .string("a")
                                .kind(FieldKind.INT)
                                .string("a")
                                .kind(FieldKind.INT)
                                .records(0)
                                .ints(0, 0)
                                .done(),
                        "column a: listed twice"),
                Arguments.of(
                        otherCatalogue().records(1).ints(1, 1, 5).done(), "Invalid catalogue position 5 in a table"),
                Arguments.of(
                        new Bytes()
                                .header()
                                .ints(1)
                                .string(Other.class.getName())
                                .ints(1)
                                .string("a")
                                .rawByte(99)
                                .done(),
                        "unknown kind 99"),
                Arguments.of(otherCatalogue().records(1).ints(1, 0, 2).done(), "Invalid row count 2"),
                Arguments.of(
                        otherCatalogue()
                                .records(1)
                                .ints(1, 0, 1)
                                .longs(1L << 32)
                                .ints(1, 7)
                                .longs(1L << 32)
                                .done(),
                        "Invalid catalogue position 7 in the link order"),
                Arguments.of(
                        otherCatalogue()
                                .records(1)
                                .ints(1, 0, 1)
                                .longs(1L << 32)
                                .ints(1, 0)
                                .longs(2L << 32)
                                .done(),
                        "in the link order is not loaded"));
    }

    @ParameterizedTest
    @MethodSource("corruptions")
    void corruptInputFailsBeforeAnyChange(byte[] bytes, String message) {
        var target = world();

        assertThatThrownBy(() -> load(target, bytes))
                .isInstanceOf(SnapshotFormatException.class)
                .hasMessageContaining(message);
        assertThat(target.entityCount()).isZero();
        assertThat(target.records().issued()).isZero();
    }

    @Test
    void anIndexLoadedTwiceIntoANonEmptyWorldFails() throws IOException {
        var bytes = otherCatalogue()
                .ints(2, 1, 1, 0, 0)
                .ints(2, 0, 1)
                .longs(1L << 32)
                .ints(1, 0, 1)
                .longs(1L << 32)
                .ints(1, 2, 0)
                .done();
        var target = world();
        var resident = target.create();

        assertThatThrownBy(() -> load(target, bytes))
                .isInstanceOf(SnapshotFormatException.class)
                .hasMessageContaining("Entity index 0 is loaded twice");
        assertThat(target.entityCount()).isEqualTo(1);
        assertThat(target.isAlive(resident)).isTrue();
    }

    @Test
    void aHugeHighWaterMarkInATinyStreamAllocatesLittle() throws Exception {
        var bytes = new Bytes().header().ints(0).ints(Integer.MAX_VALUE).done();
        var target = world();
        var clocks = new ThreadClocks();
        var before = clocks.allocated(Thread.currentThread());

        assertThatThrownBy(() -> load(target, bytes)).isInstanceOf(EOFException.class);

        var allocated = clocks.allocated(Thread.currentThread()) - before;
        assertThat(allocated).isLessThan(32L << 20);
        assertThat(target.entityCount()).isZero();
    }

    @Test
    void sourcesOfDeadTargetsFollowTheLoadingWorldsPolicy() throws IOException {
        var source = world();
        var target = source.create();
        var orphan = source.create();
        source.add(orphan, SnapshotFixtures.tie(target, 1));
        source.add(orphan, SnapshotFixtures.other(4, 4));
        source.destroy(target);
        assertThat(source.has(orphan, Tie.class)).isTrue();
        var bytes = snapshot(source);

        var none = world();
        none.create();
        load(none, bytes);
        var kept = byOther(none, 4);
        assertThat(none.has(kept, Tie.class)).isTrue();
        assertThat(cell(none, kept, Tie.class, "target")).isEqualTo(0L);

        var removing =
                world(SnapshotFixtures.otherDescriptor(), SnapshotFixtures.tieDescriptor(OnTargetDestroyed.REMOVE));
        removing.create();
        load(removing, bytes);
        var dropped = byOther(removing, 4);
        assertThat(removing.has(dropped, Tie.class)).isFalse();

        var destroying = world(
                SnapshotFixtures.otherDescriptor(), SnapshotFixtures.tieDescriptor(OnTargetDestroyed.DESTROY_SOURCE));
        destroying.create();
        load(destroying, bytes);
        assertThat(destroying.entityCount()).isEqualTo(1);
    }

    @Test
    void loadedRowsOfTrackedComponentsAreStampedAdded() throws IOException {
        var source = world();
        source.add(source.create(), SnapshotFixtures.other(1, 1));
        var bytes = snapshot(source);
        var target = world();
        var other = id(target, Other.class);
        target.track(other);
        target.advance();
        target.advance();

        load(target, bytes);

        var entity = byOther(target, 1);
        var table = target.tableOf(entity);
        assertThat(requireNonNull(table.addedStamps(other))[target.rowOf(entity)])
                .isEqualTo(target.counter());
        assertThat(requireNonNull(table.changedStamps(other))[target.rowOf(entity)])
                .isEqualTo(target.counter());
        assertThat(table.latestStamp(other)).isEqualTo(target.counter());
    }

    @Test
    void templatesRoundTrip() throws IOException {
        var world = world();
        var base = world.template()
                .with(SnapshotFixtures.sample(3, "t", Facing.WEST, 0L))
                .tag(Mark.class)
                .build();
        var derived = base.derive().with(SnapshotFixtures.other(5, 6)).build();
        var bytes = new ByteArrayOutputStream();
        world.writeTemplate(derived, new DataOutputStream(bytes));

        var loaded = world.readTemplate(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));

        var entity = world.spawn(loaded);
        assertThat(world.has(entity, Mark.class)).isTrue();
        assertThat(cell(world, entity, Sample.class, "title")).isEqualTo("t");
        assertThat(cell(world, entity, Sample.class, "scratch")).isEqualTo(7);
        assertThat(cell(world, entity, Other.class, "b")).isEqualTo(6);
        assertThatThrownBy(() -> world().writeTemplate(derived, new DataOutputStream(OutputStream.nullOutputStream())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aTemplateWhoseRelationshipTargetIsDeadIsNotRead() throws IOException {
        var world = world();
        var target = world.create();
        Template template =
                world.template().with(SnapshotFixtures.tie(target, 1)).build();
        var bytes = new ByteArrayOutputStream();
        world.writeTemplate(template, new DataOutputStream(bytes));
        world.destroy(target);

        assertThatThrownBy(() -> world.readTemplate(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not alive");
    }

    @Test
    void snapshotCallsAreRefusedDuringATickFromAnObserverAndUnderACursor() throws IOException {
        var world = world();
        world.add(world.create(), SnapshotFixtures.other(1, 1));
        var template = world.template().with(SnapshotFixtures.other(1, 1)).build();
        var bytes = snapshot(world);
        var out = new DataOutputStream(OutputStream.nullOutputStream());

        world.ticking(true);
        assertRefused(world, bytes, "during a tick");
        world.writeTemplate(template, out);
        world.ticking(false);

        world.observerDepth(1);
        assertRefused(world, bytes, "from an observer");
        world.writeTemplate(template, out);
        world.observerDepth(0);

        try (var cursor = world.query(Aspect.with(Other.class)).cursor()) {
            assertThat(cursor.next()).isTrue();
            assertRefused(world, bytes, "while a cursor is open");
            world.writeTemplate(template, out);
        }
    }

    private static void assertRefused(WorldImpl world, byte[] bytes, String message) {
        assertThatThrownBy(() -> world.writeSnapshot(new DataOutputStream(OutputStream.nullOutputStream())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(message);
        assertThatThrownBy(() -> load(world, bytes))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(message);
        assertThatThrownBy(() -> world.readTemplate(new DataInputStream(new ByteArrayInputStream(bytes))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(message);
    }

    @Test
    void trimReleasesWhatLoadsKeep() throws IOException {
        var source = world();
        populate(source);
        source.add(source.create(), SnapshotFixtures.sample(1, "a long title", Facing.NORTH, 0L));
        var bytes = snapshot(source);
        var world = world();
        load(world, bytes);
        load(world, bytes);
        assertThat(world.records().spareCapacity()).isPositive();
        assertThat(world.reader().remapCapacity()).isPositive();
        assertThat(world.reader().input().scratchCapacity()).isPositive();

        world.trim();

        assertThat(world.records().spareCapacity()).isZero();
        assertThat(world.reader().remapCapacity()).isZero();
        assertThat(world.reader().input().scratchCapacity()).isZero();
        load(world, bytes);
        assertThat(world.entityCount()).isEqualTo(source.entityCount() * 3);
    }

    @Test
    void writingAllocatesNothingOnceTheWorldWroteOnce() throws Exception {
        var world = world();
        for (var i = 0; i < 1_000; i++) {
            world.add(world.create(), SnapshotFixtures.sample(i, "title", Facing.SOUTH, 0L));
        }
        var root = world.create();
        for (var i = 0; i < 100; i++) {
            world.add(world.create(), SnapshotFixtures.tie(root, i));
        }
        var out = new DataOutputStream(OutputStream.nullOutputStream());
        var allocations = new ChangeDetectionTest.Allocations();
        for (var i = 0; i < 20; i++) {
            world.writeSnapshot(out);
        }

        var idle = allocations.read();
        idle = allocations.read() - idle;
        var before = allocations.read();
        world.writeSnapshot(out);
        var allocated = allocations.read() - before - idle;

        assertThat(allocated).isZero();
    }

    @Test
    void aDescriptorWhoseCatalogueDoesNotDescribeItsColumnsFailsTheWorld() {
        var wrong = new CellsDescriptor(Other.class, Other::new, SnapshotFixtures.OTHER, true, -1, null) {
            @Override
            public List<SerializedField> serializedFields() {
                return List.of(new SerializedField("a", FieldKind.FLOAT, 0, null));
            }
        };

        assertThatThrownBy(() -> world(wrong))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(Other.class.getName());
    }

    @Test
    void aDescriptorConfusingStringAndEnumColumnsFailsTheWorld() {
        var stringAsEnum =
                new CellsDescriptor(
                        Other.class, Other::new, List.of(Col.of("s", FieldKind.STRING, null)), true, -1, null) {
                    @Override
                    public List<SerializedField> serializedFields() {
                        return List.of(new SerializedField("s", FieldKind.ENUM, 0, Facing.class.getName()));
                    }
                };
        var enumAsString =
                new CellsDescriptor(
                        Other.class, Other::new, List.of(Col.of("e", FieldKind.ENUM, null)), true, -1, null) {
                    @Override
                    public List<SerializedField> serializedFields() {
                        return List.of(new SerializedField("e", FieldKind.STRING, 0, null));
                    }
                };

        assertThatThrownBy(() -> world(stringAsEnum))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("column s as ENUM, but its column holds java.lang.String");
        assertThatThrownBy(() -> world(enumAsString))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("column e as STRING, but its column holds " + Facing.class.getName());
    }

    @Test
    void aDescriptorListingAColumnNameTwiceFailsTheWorld() {
        var twice = new CellsDescriptor(Other.class, Other::new, SnapshotFixtures.OTHER, true, -1, null) {
            @Override
            public List<SerializedField> serializedFields() {
                return List.of(
                        new SerializedField("a", FieldKind.INT, 0, null),
                        new SerializedField("a", FieldKind.INT, 1, null));
            }
        };

        assertThatThrownBy(() -> world(twice))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("serialized column a twice");
    }

    @Test
    void fieldAndAccessorDescriptorsOverTheSameColumnsWriteTheSameBytes() throws IOException {
        var field = world();
        var accessor = world(new AccessorDescriptor());
        for (var w : List.of(field, accessor)) {
            var facings = List.of(Facing.NORTH, Facing.EAST, Facing.SOUTH);
            for (var i = 0; i < 3; i++) {
                var entity = w.create();
                w.add(entity, SnapshotFixtures.sample(i, "t" + i, facings.get(i), 0L));
                w.add(entity, SnapshotFixtures.other(i, -i));
            }
        }

        var bytes = snapshot(field);
        assertThat(snapshot(accessor)).isEqualTo(bytes);
        var fromField = world(new AccessorDescriptor());
        load(fromField, bytes);
        assertThat(snapshot(fromField)).isEqualTo(bytes);
        var fromAccessor = world();
        load(fromAccessor, snapshot(accessor));
        assertThat(snapshot(fromAccessor)).isEqualTo(bytes);
    }

    @Test
    void tablesTruncateAndGrow() {
        var descriptors = new ComponentDescriptor[] {SnapshotFixtures.sampleDescriptor()};
        var table = new Table(0, descriptors, new int[] {0}, 1);
        table.ensureCapacity(10);
        assertThat(table.capacity()).isEqualTo(10);
        for (var i = 0; i < 3; i++) {
            var row = table.append(i + 1);
            table.references(table.column(0) + 9)[row] = "t" + i;
        }

        table.truncate(1);

        assertThat(table.size()).isEqualTo(1);
        assertThat(table.entities()[1]).isZero();
        assertThat(table.references(table.column(0) + 9)[1]).isNull();
        assertThat(table.references(table.column(0) + 9)[0]).isEqualTo("t0");
        assertThatThrownBy(() -> table.truncate(2)).isInstanceOf(IllegalArgumentException.class);
    }

    private static List<Long> entities(WorldImpl world, Class<?> component) {
        var id = id(world, component);
        var found = new ArrayList<Long>();
        for (var t = 0; t < world.tables().count(); t++) {
            var table = world.tables().get(t);
            if (table.contains(id)) {
                for (var row = 0; row < table.size(); row++) {
                    found.add(table.entities()[row]);
                }
            }
        }
        return found;
    }

    private static long byPoints(WorldImpl world, int points) {
        return entities(world, Sample.class).stream()
                .filter(entity -> Integer.valueOf(points).equals(cell(world, entity, Sample.class, "points")))
                .findFirst()
                .orElseThrow();
    }

    private static long byA(WorldImpl world, int a) {
        return entities(world, Other.class).stream()
                .filter(entity -> Integer.valueOf(a).equals(cell(world, entity, Other.class, "a")))
                .findFirst()
                .orElseThrow();
    }

    private static long byOther(WorldImpl world, int a) {
        return byA(world, a);
    }

    private static long byWeight(WorldImpl world, int weight) {
        return entities(world, Tie.class).stream()
                .filter(entity -> Integer.valueOf(weight).equals(cell(world, entity, Tie.class, "weight")))
                .findFirst()
                .orElseThrow();
    }

    private static List<Long> sources(WorldImpl world, int relation, long target) {
        var sources = new ArrayList<Long>();
        for (var source = world.firstSource(relation, target);
                source != 0L;
                source = world.nextSource(relation, source)) {
            sources.add(source);
        }
        return sources;
    }

    /// Other's descriptor in the accessor shape: its codec goes through a value object, member by member, as a
    /// generated accessor codec goes through its `$C$$Impl`, rather than straight between columns and the stream.
    private static final class AccessorDescriptor extends CellsDescriptor {
        AccessorDescriptor() {
            super(Other.class, Other::new, SnapshotFixtures.OTHER, true, -1, null);
        }

        @Override
        public void writeColumns(DataOutput out, Table table, int first, int from, int to) throws IOException {
            var view = (Other) newValue();
            for (var f = 0; f < SnapshotFixtures.OTHER.size(); f++) {
                for (var row = from; row < to; row++) {
                    copyOut(table, first, row, view);
                    out.writeInt((Integer) requireNonNull(view.values()[f]));
                }
            }
        }

        @Override
        public void readColumns(SnapshotInput in, Table table, int first, int from, int to) throws IOException {
            var view = (Other) newValue();
            for (var f = 0; f < SnapshotFixtures.OTHER.size(); f++) {
                for (var row = from; row < to; row++) {
                    copyOut(table, first, row, view);
                    view.values()[f] = in.data().readInt();
                    copyIn(view, table, first, row);
                }
            }
        }
    }
}
