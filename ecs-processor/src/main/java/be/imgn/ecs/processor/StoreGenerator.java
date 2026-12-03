package be.imgn.ecs.processor;

import be.imgn.gaia.processing.source.CodeBlock;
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
/// or applies its adds without copying anything.
final class StoreGenerator {

    private StoreGenerator() {}

    /// Returns the source of `$C$$Store` for a component.
    static JavaFile generate(ComponentModel model) {
        var type = Type.newClassBuilder(model.store())
                .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .superclass(ParameterizedTypeName.of(Names.STORE_TYPE, model.type()))
                .addMethod(Method.newConstructorBuilder()
                        .addModifiers(Modifier.PUBLIC)
                        .addParameter(Names.STORE_SUPPORT, "support")
                        .addParameter(PrimitiveTypeName.INT, "componentId")
                        .addParameter(PrimitiveTypeName.BOOLEAN, "readOnly")
                        .addParameter(Parameter.newBuilder(Names.COMMANDS_TYPE, "owner")
                                .addAnnotation(Names.NULLABLE_TYPE)
                                .build())
                        .addStatement("super(support, componentId, readOnly, owner)")
                        .build())
                .addMethod(read(model))
                .addMethod(write(model))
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
                .addMethod(method("add")
                        .addParameter(PrimitiveTypeName.LONG, "entity")
                        .addStatement("checkWritable()")
                        .addStatement("checkStructural()")
                        .addStatement("support().addDefault(entity, componentId())")
                        .build())
                .addMethod(method("remove")
                        .addParameter(PrimitiveTypeName.LONG, "entity")
                        .addStatement("checkWritable()")
                        .addStatement("checkStructural()")
                        .addStatement("support().remove(entity, componentId())")
                        .build())
                .build();
        return JavaFile.newBuilder(model.store().packageName(), type)
                .addStaticImport(Objects.class, "requireNonNull")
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

    private static Method write(ComponentModel model) {
        var write = method("write")
                .addParameter(PrimitiveTypeName.LONG, "entity")
                .addParameter(model.type(), "from")
                .addStatement("requireNonNull(from, $S)", "from")
                .addStatement("checkWritable()")
                .addStatement("checkOwnerRunning()")
                .addStatement("checkAccess()")
                .addCode(locate());
        if (!model.isTag()) {
            write.addStatement("$T.$$copyIn(from, table, column, (int) location)", model.impl());
        }
        return write.build();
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
        return add.addStatement("int slot = support().record(commands, entity, componentId())")
                .addStatement("var copied = false")
                .beginControlFlow("try")
                .addStatement("$T.$$copyIn(value, support().buffer(commands, componentId()), 0, slot)", model.impl())
                .addStatement("copied = true")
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
        if (model.isTag()) {
            return add.addStatement("support().record(commands, entity, componentId())")
                    .build();
        }
        return add.addStatement("int slot = support().record(commands, entity, componentId())")
                .addStatement(
                        "$T.$$copyIn(($T) support().defaults(componentId()), support().buffer(commands, componentId()),"
                                + " 0, slot)",
                        model.impl(),
                        model.impl())
                .build();
    }

    private static Method.Builder method(String name) {
        return Method.newBuilder(name).addAnnotation(Override.class).addModifiers(Modifier.PUBLIC);
    }
}
