package be.imgn.ecs.internal;

import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.SnapshotFormatException;
import be.imgn.ecs.Template;
import be.imgn.ecs.spi.FieldKind;
import be.imgn.ecs.spi.SerializedField;
import be.imgn.ecs.spi.SnapshotInput;
import be.imgn.ecs.spi.Table;
import java.io.DataInput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/// Reads snapshots and templates into a world.
///
/// A load matches the catalogue against the world before any change, then appends the snapshot's rows to the world's
/// tables of their remaining components, reading each table's handle column and then its components' columns. Into an
/// empty world it fills the spare entity records, swapped with the live ones at the commit; into another world it
/// issues new handles and remaps entity references once every table is read. Until the commit, any throwable
/// truncates the touched tables to their sizes before the call and returns the records to their mark; after it,
/// events are recorded, relationships linked (first in the snapshot's link order, so every walk keeps its order) and
/// dead-target policies applied, in that order.
///
/// Every array it keeps (remap, touched tables, link order, pending policies, the input's string scratch) grows by
/// doubling and
/// keeps its capacity until [#trim()], so a load into a world that already has the capacity allocates no more than
/// the catalogue's matching.
final class SnapshotReader {

    private static final long[] NO_LONGS = {};
    private static final int[] NO_INTS = {};
    private static final int MIN_CAPACITY = 16;
    // The spare records are allocated at once up to this many indices, and by doubling past it, so a corrupt
    // high-water mark fails at the end of the stream rather than with an allocation of its size.
    private static final int SPARE_RESERVE_LIMIT = 1 << 20;

    private final WorldImpl world;
    private final Catalogue catalogue;
    private final SnapshotInput input = new SnapshotInput();
    private final SnapshotColumns columns;

    // Indexed by snapshot entity index: the snapshot handle loaded at that index, and its new handle; filled below
    // remapHigh by a load into a world that is not empty, cleared when it ends.
    private long[] remapFrom = NO_LONGS;
    private long[] remapTo = NO_LONGS;
    private int remapHigh;
    // Indexed by table id: its size before the load, -1 if the load did not touch it; and the touched ids.
    private int[] sizes = NO_INTS;
    private int[] touched = NO_INTS;
    private int touchedCount;
    // The dead-target policies to apply after the commit: entity and relationship.
    private long[] pendingEntities = NO_LONGS;
    private int[] pendingRelations = NO_INTS;
    private int pendingCount;
    // The link order read from a snapshot: relationship and loaded source, linked in that order after the commit.
    private int[] linkRelations = NO_INTS;
    private long[] linkEntities = NO_LONGS;
    private int linkCount;

    SnapshotReader(WorldImpl world, Catalogue catalogue) {
        this.world = world;
        this.catalogue = catalogue;
        columns = new SnapshotColumns(input, world.tables().root());
    }

    /// Reads a snapshot into the world; the caller checked the world's state.
    void readSnapshot(DataInput in) throws IOException {
        var records = world.records();
        var empty = records.alive() == 0;
        records.mark();
        input.begin(in);
        var committed = false;
        try {
            header(in, SnapshotWriter.SNAPSHOT_MAGIC, "snapshot");
            var plans = readCatalogue(in);
            var byId = match(plans);
            var highWater = readRecords(in, records, empty);
            if (!empty) {
                ensureRemap(highWater);
            }
            readTables(in, plans, highWater, empty, records);
            readLinks(in, plans, highWater, empty, records);
            if (empty) {
                checkAccounted(records);
            } else {
                remapReferences(byId);
            }
            commit(empty, records);
            committed = true;
        } finally {
            if (!committed) {
                rollback(empty, records);
                linkCount = 0;
            }
            clearRemap();
            input.end();
            if (!committed) {
                resetTouched();
            }
        }
        try {
            afterCommit();
        } finally {
            resetTouched();
        }
    }

    /// Reads a template; the caller checked the world's state.
    Template readTemplate(DataInput in) throws IOException {
        input.begin(in);
        try {
            header(in, SnapshotWriter.TEMPLATE_MAGIC, "template");
            var plans = readCatalogue(in);
            match(plans);
            var tables = in.readInt();
            if (tables != 1) {
                throw new SnapshotFormatException("A template holds one table, not " + tables);
            }
            var positions = readPositions(in, plans);
            var components = new BitSet(world.componentCount());
            for (var position : positions) {
                var id = plans.get(position).id;
                if (id >= 0) {
                    components.set(id);
                }
            }
            var ids = components.stream().toArray();
            var row = new Table(0, world.descriptors(), ids, 1);
            row.append(0L);
            for (var position : positions) {
                readComponent(plans.get(position), row, 0, 1);
            }
            checkTemplate(row, ids);
            var builder = new TemplateBuilder(world);
            for (var id : ids) {
                builder.copy(id, row, 0);
            }
            return builder.build();
        } finally {
            input.end();
        }
    }

    /// Releases every array kept for the next load.
    void trim() {
        remapFrom = NO_LONGS;
        remapTo = NO_LONGS;
        sizes = NO_INTS;
        touched = NO_INTS;
        pendingEntities = NO_LONGS;
        pendingRelations = NO_INTS;
        linkRelations = NO_INTS;
        linkEntities = NO_LONGS;
        input.trim();
    }

    /// Returns the input, for tests.
    SnapshotInput input() {
        return input;
    }

    /// Returns the length of the remap arrays, for tests.
    int remapCapacity() {
        return remapFrom.length;
    }

    private static void header(DataInput in, int magic, String what) throws IOException {
        var read = in.readInt();
        if (read != magic) {
            throw new SnapshotFormatException("Not a " + what + ": magic " + Integer.toHexString(read));
        }
        var format = in.readInt();
        if (format != SnapshotWriter.FORMAT) {
            throw new SnapshotFormatException(
                    "Unsupported " + what + " format " + format + ": expected " + SnapshotWriter.FORMAT);
        }
    }

    private List<Plan> readCatalogue(DataInput in) throws IOException {
        var count = SnapshotColumns.count(in, Integer.MAX_VALUE, "component count");
        var plans = new ArrayList<Plan>();
        var names = new HashSet<String>();
        for (var c = 0; c < count; c++) {
            var name = SnapshotColumns.name(input, "component name");
            if (!names.add(name)) {
                throw new SnapshotFormatException("Component " + name + " is listed twice");
            }
            var columnCount = SnapshotColumns.count(in, Integer.MAX_VALUE, "column count of " + name);
            var plan = new Plan(name);
            for (var k = 0; k < columnCount; k++) {
                var column = SnapshotColumns.name(input, "column name of " + name);
                var code = in.readUnsignedByte();
                if (code >= SnapshotWriter.CODES.size()) {
                    throw new SnapshotFormatException(
                            "Component " + name + ", column " + column + ": unknown kind " + code);
                }
                var kind = SnapshotWriter.CODES.get(code);
                @Nullable String enumType = null;
                String @Nullable [] constants = null;
                if (kind == FieldKind.ENUM) {
                    enumType = SnapshotColumns.name(input, "enum type of " + name + "." + column);
                    var constantCount = SnapshotColumns.count(in, Integer.MAX_VALUE, "constant count of " + enumType);
                    var read = new ArrayList<String>();
                    for (var i = 0; i < constantCount; i++) {
                        read.add(SnapshotColumns.name(input, "constant of " + enumType));
                    }
                    constants = read.toArray(String[]::new);
                }
                plan.add(column, kind, enumType, constants);
            }
            plans.add(plan.done());
        }
        return plans;
    }

    // Matches each catalogue component against the world, before any change; returns the plans by world id.
    private @Nullable Plan[] match(List<Plan> plans) throws SnapshotFormatException {
        var byId = new Plan[world.componentCount()];
        var descriptors = world.descriptors();
        for (var plan : plans) {
            var id = world.componentId(plan.name);
            if (id < 0 || !descriptors[id].serialized()) {
                continue;
            }
            plan.id = id;
            byId[id] = plan;
            plan.match(catalogue.fields(catalogue.position(id)), descriptors[id].columnCount(), catalogue, id);
        }
        return byId;
    }

    private static int readRecords(DataInput in, EntityRecords records, boolean empty) throws IOException {
        var highWater = SnapshotColumns.count(in, Integer.MAX_VALUE, "index high-water mark");
        if (empty) {
            records.beginSpare();
            records.reserveSpare(Math.min(highWater, SPARE_RESERVE_LIMIT));
        }
        for (var index = 0; index < highWater; index++) {
            var generation = in.readInt();
            if (generation < 1) {
                throw new SnapshotFormatException("Invalid generation " + generation + " of entity index " + index);
            }
            if (empty) {
                records.spareIndex(generation);
            }
        }
        var free = SnapshotColumns.count(in, highWater, "free index count");
        for (var k = 0; k < free; k++) {
            var index = readIndex(in, highWater);
            if (empty) {
                if (records.spareTable(index) != EntityRecords.UNSET) {
                    throw new SnapshotFormatException("Entity index " + index + " is free twice");
                }
                records.spareFree(index);
            }
        }
        var retired = SnapshotColumns.count(in, highWater, "retired index count");
        for (var k = 0; k < retired; k++) {
            var index = readIndex(in, highWater);
            if (empty) {
                if (records.spareTable(index) != EntityRecords.UNSET
                        || records.spareGeneration(index) != EntityRecords.MAX_GENERATION) {
                    throw new SnapshotFormatException("Entity index " + index + " cannot be retired");
                }
                records.spareRetire(index);
            }
        }
        return highWater;
    }

    private static int readIndex(DataInput in, int highWater) throws IOException {
        var index = in.readInt();
        if (index < 0 || index >= highWater) {
            throw new SnapshotFormatException("Invalid entity index " + index + ": expected 0 to " + (highWater - 1));
        }
        return index;
    }

    private void readTables(DataInput in, List<Plan> plans, int highWater, boolean empty, EntityRecords records)
            throws IOException {
        var count = SnapshotColumns.count(in, Integer.MAX_VALUE, "table count");
        var loaded = 0;
        for (var t = 0; t < count; t++) {
            var positions = readPositions(in, plans);
            var components = new BitSet(world.componentCount());
            for (var position : positions) {
                var id = plans.get(position).id;
                if (id >= 0) {
                    components.set(id);
                }
            }
            var rows = SnapshotColumns.count(in, highWater - loaded, "row count");
            var table = world.tables().forComponents(components);
            touch(table);
            var first = table.size();
            var last = first + rows;
            table.ensureCapacity(last);
            readHandles(in, table, rows, highWater, empty, records);
            loaded += rows;
            for (var position : positions) {
                readComponent(plans.get(position), table, first, last);
            }
            stamp(table, components, first, last);
        }
    }

    private static int[] readPositions(DataInput in, List<Plan> plans) throws IOException {
        var count = SnapshotColumns.count(in, plans.size(), "table component count");
        var positions = new int[count];
        var previous = -1;
        for (var k = 0; k < count; k++) {
            var position = in.readInt();
            if (position <= previous || position >= plans.size()) {
                throw new SnapshotFormatException("Invalid catalogue position " + position + " in a table");
            }
            positions[k] = position;
            previous = position;
        }
        return positions;
    }

    private void readHandles(DataInput in, Table table, int rows, int highWater, boolean empty, EntityRecords records)
            throws IOException {
        for (var r = 0; r < rows; r++) {
            var handle = in.readLong();
            var index = EntityRecords.index(handle);
            var generation = (int) (handle >>> Integer.SIZE);
            if (handle <= 0L || index < 0 || index >= highWater || generation < 1) {
                throw new SnapshotFormatException("Invalid entity handle " + handle);
            }
            if (empty) {
                if (records.spareTable(index) != EntityRecords.UNSET || records.spareGeneration(index) != generation) {
                    throw new SnapshotFormatException(
                            "Entity handle " + handle + " does not match the snapshot's entity records");
                }
                records.sparePlace(index, table.id(), table.append(handle));
            } else {
                if (remapFrom[index] != 0L) {
                    throw new SnapshotFormatException("Entity index " + index + " is loaded twice");
                }
                var entity = records.allocate();
                records.place(EntityRecords.index(entity), table.id(), table.append(entity));
                remapFrom[index] = handle;
                remapTo[index] = entity;
                remapHigh = Math.max(remapHigh, index + 1);
            }
        }
    }

    // Reads a catalogue component's columns into rows [first, last) of a table: skipped, read by the generated codec
    // on the same layout, or by the runtime's per-kind readers on an evolved one, the other columns filled with the
    // component's defaults.
    private void readComponent(Plan plan, Table table, int first, int last) throws IOException {
        columns.at(table, first, last);
        if (plan.id < 0) {
            for (var kind : plan.kinds) {
                columns.skip(kind);
            }
            return;
        }
        var descriptor = world.descriptors()[plan.id];
        var column = descriptor.columnCount() == 0 ? 0 : table.column(plan.id);
        if (plan.fills.length != 0 && first != last) {
            descriptor.copyIn(world.defaults(plan.id), table, column, first);
            for (var fill : plan.fills) {
                columns.spread(descriptor.kind(fill), column + fill);
            }
        }
        input.component(plan.name, catalogue.columnNames(plan.id), plan.constants, plan.names);
        if (plan.same) {
            if (plan.kinds.length != 0) {
                descriptor.readColumns(input, table, column, first, last);
            }
            return;
        }
        for (var c = 0; c < plan.kinds.length; c++) {
            var target = plan.targets[c];
            if (target < 0) {
                columns.skip(plan.kinds[c]);
            } else {
                columns.read(plan.kinds[c], plan.targetKinds[c], column + target, target);
            }
        }
    }

    // Loaded rows of tracked components are stamped added and changed with the counter, as a World.add between ticks.
    private void stamp(Table table, BitSet components, int first, int last) {
        if (!table.tracksAny() || first == last) {
            return;
        }
        var counter = world.counter();
        for (var id = components.nextSetBit(0); id >= 0; id = components.nextSetBit(id + 1)) {
            var added = table.addedStamps(id);
            if (added != null) {
                Arrays.fill(added, first, last, counter);
            }
            var changed = table.changedStamps(id);
            if (changed != null) {
                Arrays.fill(changed, first, last, counter);
            }
        }
    }

    private static void checkAccounted(EntityRecords records) throws SnapshotFormatException {
        for (var index = 0; index < records.spareIssued(); index++) {
            if (records.spareTable(index) == EntityRecords.UNSET) {
                throw new SnapshotFormatException("Entity index " + index + " is neither alive, free nor retired");
            }
        }
    }

    // Maps each loaded serialized reference to the new handle of the entity it named, or to 0L.
    private void remapReferences(@Nullable Plan[] byId) {
        var tables = world.tables();
        for (var k = 0; k < touchedCount; k++) {
            var table = tables.get(touched[k]);
            var first = sizes[table.id()];
            var last = table.size();
            for (var id = 0; id < byId.length; id++) {
                var plan = byId[id];
                if (plan == null || plan.remap.length == 0 || !table.contains(id)) {
                    continue;
                }
                var column = table.column(id);
                for (var target : plan.remap) {
                    var references = table.longs(column + target);
                    for (var row = first; row < last; row++) {
                        references[row] = remap(references[row]);
                    }
                }
            }
        }
    }

    private long remap(long reference) {
        var index = EntityRecords.index(reference);
        if (reference > 0L && index >= 0 && index < remapHigh && remapFrom[index] == reference) {
            return remapTo[index];
        }
        return 0L;
    }

    private void commit(boolean empty, EntityRecords records) {
        if (empty) {
            records.swapWithSpare();
        }
        var counter = world.counter();
        var tables = world.tables();
        for (var k = 0; k < touchedCount; k++) {
            var table = tables.get(touched[k]);
            if (table.tracksAny() && table.size() != sizes[table.id()]) {
                for (var id = 0; id < world.componentCount(); id++) {
                    if (table.tracks(id)) {
                        table.raiseLatestStamp(id, counter);
                    }
                }
            }
        }
    }

    private void rollback(boolean empty, EntityRecords records) {
        var tables = world.tables();
        for (var k = 0; k < touchedCount; k++) {
            var id = touched[k];
            tables.get(id).truncate(sizes[id]);
        }
        if (!empty) {
            records.rollback();
        }
    }

    // After the commit: the links of the link order, then the creation and addition events of every loaded entity (a
    // relationship that its REMOVE policy drops excepted), then the links of relationships whose target is alive and
    // that the link order left out, then the policies of the others, as a spawn with a dead target at a flush.
    private void afterCommit() {
        linkInOrder();
        var observers = world.observers();
        var tables = world.tables();
        pendingCount = 0;
        for (var k = 0; k < touchedCount; k++) {
            var table = tables.get(touched[k]);
            var components = componentsOf(table);
            if (observers != null) {
                recordEvents(observers, table, components);
            }
            link(table, components);
        }
        for (var p = 0; p < pendingCount; p++) {
            var entity = pendingEntities[p];
            if (!world.isAliveEntity(entity)) {
                continue;
            }
            var relation = pendingRelations[p];
            if (world.policy(relation) == OnTargetDestroyed.REMOVE) {
                world.dropComponent(entity, relation);
            } else {
                world.destroyEntity(entity);
            }
        }
        pendingCount = 0;
    }

    // Links the sources of the link order, in that order, each at the head of its target's list.
    private void linkInOrder() {
        var records = world.records();
        var tables = world.tables();
        for (var k = 0; k < linkCount; k++) {
            var relation = linkRelations[k];
            var entity = linkEntities[k];
            if (world.linked(relation, entity)) {
                continue;
            }
            var index = EntityRecords.index(entity);
            var table = tables.get(records.table(index));
            world.relink(relation, entity, false, 0L, world.target(table, records.row(index), relation));
        }
        linkCount = 0;
    }

    // Reads the link order. Each entry names a loaded source holding a relationship; one of a component this world
    // skips, or that is no longer a relationship here, is left out.
    private void readLinks(DataInput in, List<Plan> plans, int highWater, boolean empty, EntityRecords records)
            throws IOException {
        var count = SnapshotColumns.count(in, Integer.MAX_VALUE, "linked source count");
        linkCount = 0;
        var tables = world.tables();
        for (var k = 0; k < count; k++) {
            var position = in.readInt();
            if (position < 0 || position >= plans.size()) {
                throw new SnapshotFormatException("Invalid catalogue position " + position + " in the link order");
            }
            var handle = in.readLong();
            var entity = loadedSource(handle, highWater, empty, records);
            var index = EntityRecords.index(entity);
            var table = empty ? records.spareTable(index) : records.table(index);
            var plan = plans.get(position);
            if (plan.id < 0 || world.relationTarget(plan.id) < 0) {
                continue;
            }
            if (!tables.get(table).contains(plan.id)) {
                throw new SnapshotFormatException(
                        "Entity handle " + handle + " in the link order does not hold " + plan.name);
            }
            if (linkCount == linkEntities.length) {
                var capacity = Math.max(MIN_CAPACITY, linkEntities.length * 2);
                linkRelations = Arrays.copyOf(linkRelations, capacity);
                linkEntities = Arrays.copyOf(linkEntities, capacity);
            }
            linkRelations[linkCount] = plan.id;
            linkEntities[linkCount] = entity;
            linkCount++;
        }
    }

    // The entity a handle of the link order names once loaded.
    private long loadedSource(long handle, int highWater, boolean empty, EntityRecords records)
            throws SnapshotFormatException {
        var index = EntityRecords.index(handle);
        if (handle > 0L && index >= 0 && index < highWater) {
            if (empty
                    && records.spareTable(index) >= 0
                    && records.spareGeneration(index) == (int) (handle >>> Integer.SIZE)) {
                return handle;
            }
            if (!empty && remapFrom[index] == handle) {
                return remapTo[index];
            }
        }
        throw new SnapshotFormatException("Entity handle " + handle + " in the link order is not loaded");
    }

    private void recordEvents(Observers observers, Table table, int[] components) {
        var entities = table.entities();
        // A creation observer that matches no loaded table sees none of its entities, unless a dead-target policy
        // moves them to another table first.
        var creates = observers.createObservedIn(table.id());
        for (var id : components) {
            creates |= world.relationTarget(id) >= 0;
        }
        for (var row = sizes[table.id()]; row < table.size(); row++) {
            var entity = entities[row];
            if (creates) {
                observers.created(entity);
            }
            for (var id : components) {
                if (observers.addObserved(id) && !dropped(table, row, id)) {
                    observers.added(id, entity);
                }
            }
        }
    }

    private void link(Table table, int[] components) {
        var entities = table.entities();
        for (var id : components) {
            if (world.relationTarget(id) < 0) {
                continue;
            }
            for (var row = sizes[table.id()]; row < table.size(); row++) {
                var target = world.target(table, row, id);
                if (world.isAliveEntity(target)) {
                    if (!world.linked(id, entities[row])) {
                        world.relink(id, entities[row], false, 0L, target);
                    }
                } else if (world.policy(id) != OnTargetDestroyed.NONE) {
                    pend(entities[row], id);
                }
            }
        }
    }

    private boolean dropped(Table table, int row, int id) {
        return world.relationTarget(id) >= 0
                && world.policy(id) == OnTargetDestroyed.REMOVE
                && !world.isAliveEntity(world.target(table, row, id));
    }

    private int[] componentsOf(Table table) {
        var count = 0;
        for (var id = 0; id < world.componentCount(); id++) {
            if (table.contains(id)) {
                count++;
            }
        }
        var components = new int[count];
        var k = 0;
        for (var id = 0; id < world.componentCount(); id++) {
            if (table.contains(id)) {
                components[k++] = id;
            }
        }
        return components;
    }

    private void pend(long entity, int relation) {
        if (pendingCount == pendingEntities.length) {
            var capacity = Math.max(MIN_CAPACITY, pendingCount * 2);
            pendingEntities = Arrays.copyOf(pendingEntities, capacity);
            pendingRelations = Arrays.copyOf(pendingRelations, capacity);
        }
        pendingEntities[pendingCount] = entity;
        pendingRelations[pendingCount] = relation;
        pendingCount++;
    }

    // The checks of a template value: no provisional reference, and each relationship's target alive.
    private void checkTemplate(Table row, int[] ids) throws SnapshotFormatException {
        for (var id : ids) {
            var references = world.referenceColumns(id);
            if (references == null) {
                continue;
            }
            var first = row.column(id);
            for (var column : references) {
                var reference = row.longs(first + column)[0];
                if (reference < 0L) {
                    throw new SnapshotFormatException("Entity reference " + reference + " of a "
                            + world.componentName(id) + " value has bit 63 set");
                }
            }
        }
        for (var id : ids) {
            if (world.relationTarget(id) >= 0) {
                var target = world.target(row, 0, id);
                if (!world.isAliveEntity(target)) {
                    throw new IllegalArgumentException(
                            "The target " + target + " of the template's " + world.componentName(id) + " is not alive");
                }
            }
        }
    }

    private void touch(Table table) {
        var id = table.id();
        if (id >= sizes.length) {
            var old = sizes.length;
            sizes = Arrays.copyOf(sizes, Math.max(MIN_CAPACITY, Math.max(id + 1, old * 2)));
            Arrays.fill(sizes, old, sizes.length, -1);
        }
        if (sizes[id] >= 0) {
            return;
        }
        sizes[id] = table.size();
        if (touchedCount == touched.length) {
            touched = Arrays.copyOf(touched, Math.max(MIN_CAPACITY, touchedCount * 2));
        }
        touched[touchedCount++] = id;
    }

    private void resetTouched() {
        for (var k = 0; k < touchedCount; k++) {
            sizes[touched[k]] = -1;
        }
        touchedCount = 0;
    }

    private void ensureRemap(int highWater) {
        if (remapFrom.length < highWater) {
            var capacity = Math.max(highWater, remapFrom.length * 2);
            remapFrom = new long[capacity];
            remapTo = new long[capacity];
        }
    }

    private void clearRemap() {
        Arrays.fill(remapFrom, 0, remapHigh, 0L);
        Arrays.fill(remapTo, 0, remapHigh, 0L);
        remapHigh = 0;
    }

    /// How a catalogue component loads into this world.
    private static final class Plan {

        private final String name;
        private final List<String> columnList = new ArrayList<>();
        private final List<FieldKind> kindList = new ArrayList<>();
        private final List<@Nullable String> enumTypeList = new ArrayList<>();
        private final List<String @Nullable []> constantList = new ArrayList<>();
        // The snapshot's columns.
        private String[] columns = {};
        private FieldKind[] kinds = {};
        // The world's component id, -1 for a component skipped.
        private int id = -1;
        // Same layout: read by the generated codec.
        private boolean same;
        // Per snapshot column: the world's column and its kind, -1 for a column skipped.
        private int[] targets = NO_INTS;
        private FieldKind[] targetKinds = {};
        // The world's columns filled with defaults, and the entity reference columns read from the snapshot.
        private int[] fills = NO_INTS;
        private int[] remap = NO_INTS;
        // Indexed by the world's column: per enum column, the world's constant for each snapshot name, and the names.
        private @Nullable Enum<?> @Nullable [] @Nullable [] constants;
        private String[] @Nullable [] names = new String[0][];

        Plan(String name) {
            this.name = name;
        }

        void add(String column, FieldKind kind, @Nullable String enumType, String @Nullable [] constantNames) {
            columnList.add(column);
            kindList.add(kind);
            enumTypeList.add(enumType);
            constantList.add(constantNames);
        }

        Plan done() {
            columns = columnList.toArray(String[]::new);
            kinds = kindList.toArray(FieldKind[]::new);
            return this;
        }

        // Matches the snapshot's columns with the world's serialized columns: same layout when names, kinds and enum
        // types are equal in order; else by name, each kind change a widening conversion.
        void match(SerializedField[] fields, int columnCount, Catalogue catalogue, int componentId)
                throws SnapshotFormatException {
            same = sameLayout(fields);
            targets = new int[columns.length];
            targetKinds = new FieldKind[columns.length];
            var written = new boolean[columnCount];
            var references = new int[columns.length];
            var referenceCount = 0;
            var seen = new HashSet<String>();
            for (var c = 0; c < columns.length; c++) {
                if (!seen.add(columns[c])) {
                    throw new SnapshotFormatException(
                            "Component " + name + ", column " + columns[c] + ": listed twice");
                }
                var field = same ? fields[c] : find(fields, columns[c]);
                targets[c] = field == null ? -1 : field.column();
                if (field == null) {
                    continue;
                }
                check(c, field);
                targetKinds[c] = field.kind();
                written[field.column()] = true;
                if (field.kind() == FieldKind.ENTITY_REF) {
                    references[referenceCount++] = field.column();
                }
                if (field.kind() == FieldKind.ENUM) {
                    matchEnum(c, field.column(), columnCount, catalogue.constants(componentId, field.column()));
                }
            }
            remap = Arrays.copyOf(references, referenceCount);
            fills = unwritten(written);
        }

        private boolean sameLayout(SerializedField[] fields) {
            if (fields.length != columns.length) {
                return false;
            }
            for (var c = 0; c < columns.length; c++) {
                if (!fields[c].name().equals(columns[c])
                        || fields[c].kind() != kinds[c]
                        || !equal(fields[c].enumType(), enumTypeList.get(c))) {
                    return false;
                }
            }
            return true;
        }

        private void check(int c, SerializedField field) throws SnapshotFormatException {
            if (!SnapshotColumns.loads(kinds[c], field.kind())) {
                throw new SnapshotFormatException("Component " + name + ", column " + columns[c] + ": a "
                        + kindName(kinds[c]) + " column cannot load into a " + kindName(field.kind()) + " column");
            }
            if (field.kind() == FieldKind.ENUM && !equal(field.enumType(), enumTypeList.get(c))) {
                throw new SnapshotFormatException("Component " + name + ", column " + columns[c]
                        + ": the enum type changed from " + enumTypeList.get(c) + " to " + field.enumType());
            }
        }

        private void matchEnum(int c, int target, int columnCount, Enum<?>[] worldConstants) {
            var enumConstants = constants;
            if (enumConstants == null) {
                enumConstants = new Enum<?>[columnCount][];
                constants = enumConstants;
                names = new String[columnCount][];
            }
            var snapshotNames = constantList.get(c);
            var snapshotConstants = snapshotNames == null ? new String[0] : snapshotNames;
            names[target] = snapshotConstants;
            enumConstants[target] = byName(snapshotConstants, worldConstants);
        }

        private static int[] unwritten(boolean[] written) {
            var count = 0;
            for (var w : written) {
                if (!w) {
                    count++;
                }
            }
            var unwritten = new int[count];
            var k = 0;
            for (var t = 0; t < written.length; t++) {
                if (!written[t]) {
                    unwritten[k++] = t;
                }
            }
            return unwritten;
        }

        private static @Nullable SerializedField find(SerializedField[] fields, String column) {
            for (var field : fields) {
                if (field.name().equals(column)) {
                    return field;
                }
            }
            return null;
        }

        private static @Nullable Enum<?>[] byName(String[] names, Enum<?>[] constants) {
            var matched = new Enum<?>[names.length];
            for (var i = 0; i < names.length; i++) {
                for (var constant : constants) {
                    if (constant.name().equals(names[i])) {
                        matched[i] = constant;
                        break;
                    }
                }
            }
            return matched;
        }

        private static boolean equal(@Nullable String a, @Nullable String b) {
            return a == null ? b == null : a.equals(b);
        }

        private static String kindName(FieldKind kind) {
            return switch (kind) {
                case STRING -> "String";
                case ENUM -> "enum";
                case ENTITY_REF -> "@EntityRef long";
                default -> kind.name().toLowerCase(Locale.ROOT);
            };
        }
    }
}
