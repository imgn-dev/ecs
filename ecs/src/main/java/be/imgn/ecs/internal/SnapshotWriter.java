package be.imgn.ecs.internal;

import be.imgn.ecs.spi.FieldKind;
import be.imgn.ecs.spi.Snapshots;
import be.imgn.ecs.spi.Table;
import java.io.DataOutput;
import java.io.IOException;
import java.util.List;
import org.jspecify.annotations.Nullable;

/// Writes a world's snapshots and templates; allocates nothing.
///
/// Format, big-endian: the header (`int` magic, `int` format number); the catalogue (component count, then per
/// component its binary name, its column count and per column its name, its [FieldKind] as a byte, and for an enum
/// its binary name, constant count and constant names in ordinal order); for a snapshot, the entity records
/// (high-water mark, the generation of every index below it, the free stack bottom first, the retired indices); the
/// table count, then per table its component count and catalogue positions (ascending), and for a snapshot its row
/// count and handle column; then each data component's columns; for a snapshot, last, the link order: the count of
/// linked sources, then per source its relationship's catalogue position and its handle, each target's list from its
/// tail to its head, so linking them in that order at the heads of their lists gives every walk its order again.
/// Strings are an `int` UTF-16 code-unit count (`-1`
/// for `null`) and the code units.
final class SnapshotWriter {

    /// The magic of a snapshot: `ECSW`.
    static final int SNAPSHOT_MAGIC = 0x45435357;
    /// The magic of a template: `ECST`.
    static final int TEMPLATE_MAGIC = 0x45435354;
    /// The format number.
    static final int FORMAT = 2;
    /// The column kinds in the order of the bytes the format stores for them.
    static final List<FieldKind> CODES = List.of(
            FieldKind.BOOLEAN,
            FieldKind.BYTE,
            FieldKind.SHORT,
            FieldKind.CHAR,
            FieldKind.INT,
            FieldKind.LONG,
            FieldKind.FLOAT,
            FieldKind.DOUBLE,
            FieldKind.STRING,
            FieldKind.ENUM,
            FieldKind.ENTITY_REF);

    private final WorldImpl world;
    private final Catalogue catalogue;

    SnapshotWriter(WorldImpl world, Catalogue catalogue) {
        this.world = world;
        this.catalogue = catalogue;
    }

    /// Writes a snapshot of the world.
    void writeSnapshot(DataOutput out) throws IOException {
        out.writeInt(SNAPSHOT_MAGIC);
        out.writeInt(FORMAT);
        writeCatalogue(out, null);
        writeRecords(out, world.records());
        var tables = world.tables();
        var count = 0;
        for (var id = 0; id < tables.count(); id++) {
            if (tables.get(id).size() != 0) {
                count++;
            }
        }
        out.writeInt(count);
        for (var id = 0; id < tables.count(); id++) {
            var table = tables.get(id);
            if (table.size() != 0) {
                writeTable(out, table);
            }
        }
        writeLinks(out);
    }

    /// Writes a template: its catalogue, then one table section without row count or handles.
    void writeTemplate(TemplateState template, DataOutput out) throws IOException {
        var row = template.row();
        out.writeInt(TEMPLATE_MAGIC);
        out.writeInt(FORMAT);
        var count = writeCatalogue(out, row);
        out.writeInt(1);
        out.writeInt(count);
        for (var position = 0; position < count; position++) {
            out.writeInt(position);
        }
        writeColumns(out, row, 0, 1);
    }

    // Writes the catalogue of the serialized components a table holds, or of all of them; returns their count.
    private int writeCatalogue(DataOutput out, @Nullable Table only) throws IOException {
        var count = 0;
        for (var position = 0; position < catalogue.size(); position++) {
            if (only == null || only.contains(catalogue.id(position))) {
                count++;
            }
        }
        out.writeInt(count);
        for (var position = 0; position < catalogue.size(); position++) {
            var id = catalogue.id(position);
            if (only != null && !only.contains(id)) {
                continue;
            }
            Snapshots.writeString(out, catalogue.name(position));
            var fields = catalogue.fields(position);
            out.writeInt(fields.length);
            for (var field : fields) {
                Snapshots.writeString(out, field.name());
                out.writeByte(code(field.kind()));
                if (field.kind() == FieldKind.ENUM) {
                    Snapshots.writeString(out, field.enumType());
                    var constants = catalogue.constants(id, field.column());
                    out.writeInt(constants.length);
                    for (var constant : constants) {
                        Snapshots.writeString(out, constant.name());
                    }
                }
            }
        }
        return count;
    }

    /// Returns the byte a snapshot stores for a column kind: its position in [#CODES].
    static int code(FieldKind kind) {
        return CODES.indexOf(kind);
    }

    private static void writeRecords(DataOutput out, EntityRecords records) throws IOException {
        var issued = records.issued();
        out.writeInt(issued);
        var retired = 0;
        for (var index = 0; index < issued; index++) {
            out.writeInt(records.generation(index));
            if (records.retired(index)) {
                retired++;
            }
        }
        out.writeInt(records.freeCount());
        for (var position = 0; position < records.freeCount(); position++) {
            out.writeInt(records.freeAt(position));
        }
        out.writeInt(retired);
        for (var index = 0; index < issued; index++) {
            if (records.retired(index)) {
                out.writeInt(index);
            }
        }
    }

    private void writeTable(DataOutput out, Table table) throws IOException {
        var count = 0;
        for (var position = 0; position < catalogue.size(); position++) {
            if (table.contains(catalogue.id(position))) {
                count++;
            }
        }
        out.writeInt(count);
        for (var position = 0; position < catalogue.size(); position++) {
            if (table.contains(catalogue.id(position))) {
                out.writeInt(position);
            }
        }
        var size = table.size();
        out.writeInt(size);
        var entities = table.entities();
        for (var row = 0; row < size; row++) {
            out.writeLong(entities[row]);
        }
        writeColumns(out, table, 0, size);
    }

    // The link order: every source linked under a serialized relationship, each list written once, from the source at
    // its head, tail first.
    private void writeLinks(DataOutput out) throws IOException {
        var relations = world.relations();
        var count = 0;
        if (relations != null) {
            for (var position = 0; position < catalogue.size(); position++) {
                count += linkedSources(relations, catalogue.id(position));
            }
        }
        out.writeInt(count);
        if (relations == null || count == 0) {
            return;
        }
        var records = world.records();
        var tables = world.tables();
        for (var position = 0; position < catalogue.size(); position++) {
            var id = catalogue.id(position);
            if (world.relationTarget(id) < 0 || !relations.linked(id)) {
                continue;
            }
            for (var t = 0; t < tables.count(); t++) {
                var table = tables.get(t);
                if (!table.contains(id)) {
                    continue;
                }
                var entities = table.entities();
                for (var row = 0; row < table.size(); row++) {
                    var head = EntityRecords.index(entities[row]) + 1;
                    if (relations.first(id, world.target(table, row, id)) != head) {
                        continue;
                    }
                    writeList(out, relations, records, position, head);
                }
            }
        }
    }

    // Writes one list of sources, given its head as index + 1, from its tail to its head.
    private void writeList(DataOutput out, Relations relations, EntityRecords records, int position, int head)
            throws IOException {
        var id = catalogue.id(position);
        var tail = head;
        for (var next = relations.next(id, tail - 1); next != Relations.END; next = relations.next(id, tail - 1)) {
            tail = next;
        }
        for (var source = tail; source != 0; source = relations.previous(id, source - 1)) {
            out.writeInt(position);
            out.writeLong(records.handle(source - 1));
        }
    }

    // The number of sources linked under a relationship; 0 for another component.
    private int linkedSources(Relations relations, int id) {
        if (world.relationTarget(id) < 0 || !relations.linked(id)) {
            return 0;
        }
        var count = 0;
        var tables = world.tables();
        for (var t = 0; t < tables.count(); t++) {
            var table = tables.get(t);
            if (table.contains(id)) {
                var entities = table.entities();
                for (var row = 0; row < table.size(); row++) {
                    if (relations.next(id, EntityRecords.index(entities[row])) != 0) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    // Each data component's serialized columns, in catalogue order.
    private void writeColumns(DataOutput out, Table table, int from, int to) throws IOException {
        var descriptors = world.descriptors();
        for (var position = 0; position < catalogue.size(); position++) {
            var id = catalogue.id(position);
            if (table.contains(id) && catalogue.fields(position).length != 0) {
                descriptors[id].writeColumns(out, table, table.column(id), from, to);
            }
        }
    }
}
