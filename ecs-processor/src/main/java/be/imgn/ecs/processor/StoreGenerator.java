package be.imgn.ecs.processor;

import be.imgn.gaia.processing.source.CodeBlock;
import be.imgn.gaia.processing.source.Field;
import be.imgn.gaia.processing.source.JavaFile;
import be.imgn.gaia.processing.source.Method;
import be.imgn.gaia.processing.source.Parameter;
import be.imgn.gaia.processing.source.ParameterizedTypeName;
import be.imgn.gaia.processing.source.PrimitiveTypeName;
import be.imgn.gaia.processing.source.Type;
import java.util.Objects;
import javax.lang.model.element.Modifier;

/// Generates `$C$$Store`, the final store of a component: random access to any entity's component, values copied in
/// and out by `$C$$Impl`'s value copies, and its adds and removes, recorded into `Commands` or immediate. Final, so
/// that every call site of a user's `Store<C>` stays monomorphic. A tag's store checks presence only, and records
/// or applies its adds without copying anything. A read through a cursor copies the cursor's row through a `$C$$Impl`
/// view, attached again only when the cursor's columns differ from the last ones read. A write to a table that tracks
/// the component compares the value with the row and stamps a change: with the start of the system that owns the
/// store, which it carries, or with the world's counter for a store without an owner. Recording a value with entity
/// references checks each handle once copied into the buffer. A relationship's store is a `RelationStore`: its adds
/// take a value, and its write leaves the target as it is.
final class StoreGenerator {

    private StoreGenerator() {}

    /// Returns the source of `$C$$Store` for a component.
    static JavaFile generate(ComponentModel model) {
        var type = Type.newClassBuilder(model.store())
                .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .superclass(ParameterizedTypeName.of(
                        model.relation() == null ? Names.STORE_TYPE : Names.RELATION_STORE_TYPE, model.type()))
                .addField(Field.newBuilder(Names.COLUMNS, "cursorColumns", Modifier.PRIVATE)
                        .addAnnotation(Names.NULLABLE_TYPE)
                        .build());
        if (!model.isTag()) {
            type.addField(PrimitiveTypeName.INT, "stamp", Modifier.PRIVATE);
            type.addField(Field.newBuilder(model.impl(), "cursorView", Modifier.PRIVATE, Modifier.FINAL)
                    .initializer("new $T()", model.impl())
                    .build());
        }
        type.addMethod(constructor())
                .addMethod(read(model))
                .addMethod(readCursor(model))
                .addMethod(attachCursor(model))
                .addMethod(write(model))
                .addMethod(stamp(model))
                .addMethod(method("has")
                        .returns(PrimitiveTypeName.BOOLEAN)
                        .addParameter(PrimitiveTypeName.LONG, "entity")
                        .addStatement("checkAccess()")
                        .addStatement("return support().has(entity, componentId())")
                        .build())
                .addMethod(recordValue(model))
                .addMethod(recordDefault(model))
                .addMethod(method("remove")
                        .addParameter(Names.COMMANDS_TYPE, "commands")
                        .addParameter(PrimitiveTypeName.LONG, "entity")
                        .addStatement("requireNonNull(commands, $S)", "commands")
                        .addStatement("checkWritable()")
                        .addStatement("checkAccess()")
                        .addStatement("support().recordRemove(commands, entity, componentId())")
                        .build())
                .addMethod(method("add")
                        .addParameter(PrimitiveTypeName.LONG, "entity")
                        .addParameter(model.type(), "value")
                        .addStatement("requireNonNull(value, $S)", "value")
                        .addStatement("checkWritable()")
                        .addStatement("checkStructural()")
                        .addStatement("support().addValue(entity, componentId(), value)")
                        .build())
                .addMethod(immediateDefault(model))
                .addMethod(method("remove")
                        .addParameter(PrimitiveTypeName.LONG, "entity")
                        .addStatement("checkWritable()")
                        .addStatement("checkStructural()")
                        .addStatement("support().remove(entity, componentId())")
                        .build());
        return JavaFile.newBuilder(model.store().packageName(), type.build())
                .addStaticImport(Objects.class, "requireNonNull")
                .build();
    }

    private static Method constructor() {
        return Method.newConstructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(Names.STORE_SUPPORT, "support")
                .addParameter(PrimitiveTypeName.INT, "componentId")
                .addParameter(PrimitiveTypeName.BOOLEAN, "readOnly")
                .addParameter(Parameter.newBuilder(Names.COMMANDS_TYPE, "owner")
                        .addAnnotation(Names.NULLABLE_TYPE)
                        .build())
                .addStatement("super(support, componentId, readOnly, owner)")
                .build();
    }

    private static Method read(ComponentModel model) {
        var read = method("read")
                .addParameter(PrimitiveTypeName.LONG, "entity")
                .addParameter(model.type(), "into")
                .addStatement("requireNonNull(into, $S)", "into")
                .addStatement("checkAccess()")
                .addCode(locate());
        if (!model.isTag()) {
            read.addStatement("$T.$$copyOut(table, column, (int) location, into)", model.impl());
        }
        return read.build();
    }

    // The cursor's columns are the holder of its table's arrays, replaced whenever they change, so one reference
    // compare tells whether the view still reads the right arrays.
    private static Method readCursor(ComponentModel model) {
        var read = method("read")
                .addParameter(Names.CURSOR_TYPE, "cursor")
                .addParameter(model.type(), "into")
                .addStatement("requireNonNull(into, $S)", "into")
                .addStatement("checkAccess()")
                .addStatement("var columns = $T.columns(cursor)", Names.CURSORS)
                .beginControlFlow("if (columns != cursorColumns)")
                .addStatement("attachCursor(cursor, columns)")
                .endControlFlow();
        if (!model.isTag()) {
            read.addStatement("cursorView.$$row($T.row(cursor))", Names.CURSORS)
                    .addStatement("cursorView.$$copyTo(into)");
        }
        return read.build();
    }

    private static Method attachCursor(ComponentModel model) {
        var attach = Method.newBuilder("attachCursor")
                .addModifiers(Modifier.PRIVATE)
                .addParameter(Names.CURSOR_TYPE, "cursor")
                .addParameter(Names.COLUMNS, "columns")
                .addStatement("int column = $T.table(cursor).column(componentId())", Names.CURSORS)
                .beginControlFlow("if (column < 0)")
                .addStatement("throw support().missing(cursor.entity(), componentId())")
                .endControlFlow();
        if (!model.isTag()) {
            attach.addStatement("cursorView.$$attach(columns, column)");
        }
        return attach.addStatement("cursorColumns = columns").build();
    }

    private static Method write(ComponentModel model) {
        var write = method("write")
                .addParameter(PrimitiveTypeName.LONG, "entity")
                .addParameter(model.type(), "from")
                .addStatement("requireNonNull(from, $S)", "from")
                .addStatement("checkWritable()")
                .addStatement("checkOwnerRunning()")
                .addStatement("checkAccess()")
                .addCode(locate());
        if (model.isTag()) {
            return write.build();
        }
        return write.addStatement("int row = (int) location")
                .addStatement("int[] changed = table.changedStamps(componentId())")
                .beginControlFlow("if (changed == null)")
                .addStatement(
                        "$T.$L(from, table, column, row)",
                        model.impl(),
                        model.relation() == null ? "$copyIn" : "$copyInBack")
                .nextControlFlow("else if ($T.$$copyInChanged(from, table, column, row))", model.impl())
                .addStatement("int stamp = owned() ? this.stamp : support().counter()")
                .addStatement("changed[row] = stamp")
                .addStatement("table.raiseLatestStamp(componentId(), stamp)")
                .endControlFlow()
                .build();
    }

    // The start of the system that owns the store, which its writes stamp; called by the system's run, right after it
    // takes its start. A tag's store has no value to write, so nothing to stamp.
    private static Method stamp(ComponentModel model) {
        var stamp =
                Method.newBuilder("stamp").addModifiers(Modifier.PUBLIC).addParameter(PrimitiveTypeName.INT, "start");
        if (!model.isTag()) {
            stamp.addStatement("this.stamp = start");
        }
        return stamp.build();
    }

    // One decode and check of the handle, then the component's columns in the entity's table, or IAE if it lacks C.
    private static CodeBlock locate() {
        return CodeBlock.newBuilder()
                .addStatement("long location = support().locate(entity)")
                .addStatement("var table = support().table((int) (location >>> 32))")
                .addStatement("int column = table.column(componentId())")
                .beginControlFlow("if (column < 0)")
                .addStatement("throw support().missing(entity, componentId())")
                .endControlFlow()
                .build();
    }

    // The value is copied into the buffer now; if the copy throws (a user's getter), the add just recorded is dropped,
    // so the buffer never applies a half-copied value.
    private static Method recordValue(ComponentModel model) {
        var add = method("add")
                .addParameter(Names.COMMANDS_TYPE, "commands")
                .addParameter(PrimitiveTypeName.LONG, "entity")
                .addParameter(model.type(), "value")
                .addStatement("requireNonNull(commands, $S)", "commands")
                .addStatement("requireNonNull(value, $S)", "value")
                .addStatement("checkWritable()")
                .addStatement("checkAccess()");
        if (model.isTag()) {
            return add.addStatement("support().record(commands, entity, componentId())")
                    .build();
        }
        add.addStatement("var buffer = support().record(commands, entity, componentId())")
                .addStatement("var copied = false")
                .beginControlFlow("try");
        if (!model.hasEntityRefs()) {
            add.addStatement("$T.$$copyIn(value, buffer, 0, buffer.size() - 1)", model.impl());
        } else {
            // Each handle is checked once copied, so a getter is read once: a provisional one (bit 63) must be in
            // range.
            add.addStatement("int row = buffer.size() - 1")
                    .addStatement("$T.$$copyIn(value, buffer, 0, row)", model.impl());
            for (var member : model.members()) {
                if (member.entityRef()) {
                    var cell = "r" + member.index();
                    add.addStatement("long $L = buffer.longs($L)[row]", cell, member.index())
                            .beginControlFlow("if ($L < 0L)", cell)
                            .addStatement("support().checkReference(commands, $L)", cell)
                            .endControlFlow();
                }
            }
        }
        return add.addStatement("copied = true")
                .nextControlFlow("finally")
                .beginControlFlow("if (!copied)")
                .addStatement("support().unrecord(commands)")
                .endControlFlow()
                .endControlFlow()
                .build();
    }

    // The default instance is the world's detached $C$$Impl, so the cast to it needs no unchecked conversion, and its
    // copy calls only generated accessors, which cannot throw.
    private static Method recordDefault(ComponentModel model) {
        var add = method("add")
                .addParameter(Names.COMMANDS_TYPE, "commands")
                .addParameter(PrimitiveTypeName.LONG, "entity")
                .addStatement("requireNonNull(commands, $S)", "commands")
                .addStatement("checkWritable()")
                .addStatement("checkAccess()");
        if (model.relation() != null) {
            return add.addCode(valueless(model)).build();
        }
        if (model.isTag()) {
            return add.addStatement("support().record(commands, entity, componentId())")
                    .build();
        }
        return add.addStatement("var buffer = support().record(commands, entity, componentId())")
                .addStatement(
                        "$T.$$copyIn(($T) support().defaults(componentId()), buffer, 0, buffer.size() - 1)",
                        model.impl(),
                        model.impl())
                .build();
    }

    // The immediate add of the default value; a relationship has no default target, so it is added with a value only.
    private static Method immediateDefault(ComponentModel model) {
        var add = method("add")
                .addParameter(PrimitiveTypeName.LONG, "entity")
                .addStatement("checkWritable()")
                .addStatement("checkStructural()");
        return model.relation() != null
                ? add.addCode(valueless(model)).build()
                : add.addStatement("support().addDefault(entity, componentId())")
                        .build();
    }

    private static CodeBlock valueless(ComponentModel model) {
        return CodeBlock.of(
                "throw new $T($S + $T.class.getName());\n",
                IllegalArgumentException.class,
                "A relationship is added with a value: ",
                model.type());
    }

    private static Method.Builder method(String name) {
        return Method.newBuilder(name).addAnnotation(Override.class).addModifiers(Modifier.PUBLIC);
    }
}
