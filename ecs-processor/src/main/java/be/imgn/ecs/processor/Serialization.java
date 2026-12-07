package be.imgn.ecs.processor;

import be.imgn.ecs.processor.ComponentModel.SerializedColumn;
import be.imgn.gaia.processing.source.ArrayTypeName;
import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.CodeBlock;
import be.imgn.gaia.processing.source.Field;
import be.imgn.gaia.processing.source.Method;
import be.imgn.gaia.processing.source.ParameterizedTypeName;
import be.imgn.gaia.processing.source.PrimitiveTypeName;
import be.imgn.gaia.processing.source.Type;
import be.imgn.gaia.processing.source.TypeName;
import be.imgn.gaia.processing.source.WildcardTypeName;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import javax.lang.model.element.Modifier;

/// Generates the snapshot members of a serialized component's descriptor: its catalogue entry, `serializedFields()`,
/// the constants of its enum columns, and its codec, which fetches each serialized column of a table once and reads or
/// writes it over a range of rows, in layout order.
final class Serialization {

    private static final ClassName LIST = ClassName.of("java.util", "List");
    private static final ClassName ENUM = ClassName.of("java.lang", "Enum");

    private Serialization() {}

    /// Adds the snapshot members to the descriptor of a serialized component: `serialized()` and `serializedFields()`
    /// always, tags included; the codec only when it has a serialized column; `enumConstants` only when it has an
    /// enum column.
    static void addTo(Type.Builder type, ComponentModel model) {
        var columns = model.serializedColumns();
        var entries = columns.stream().map(Serialization::entry).toList();
        type.addField(Field.newBuilder(
                                ParameterizedTypeName.of(LIST, Names.SERIALIZED_FIELD),
                                "SERIALIZED",
                                Modifier.PRIVATE,
                                Modifier.STATIC,
                                Modifier.FINAL)
                        .initializer(
                                entries.isEmpty()
                                        ? CodeBlock.of("$T.of()", List.class)
                                        : CodeBlock.of("$T.of(\n$L)", List.class, CodeBlock.join(entries, ",\n")))
                        .build())
                .addMethod(Method.newBuilder("serialized")
                        .addAnnotation(Override.class)
                        .addModifiers(Modifier.PUBLIC)
                        .returns(PrimitiveTypeName.BOOLEAN)
                        .addStatement("return true")
                        .build())
                .addMethod(Method.newBuilder("serializedFields")
                        .addAnnotation(Override.class)
                        .addModifiers(Modifier.PUBLIC)
                        .returns(ParameterizedTypeName.of(LIST, Names.SERIALIZED_FIELD))
                        .addStatement("return SERIALIZED")
                        .build());
        if (columns.stream().anyMatch(column -> column.kind().equals("ENUM"))) {
            type.addMethod(enumConstants(columns));
        }
        if (!columns.isEmpty()) {
            type.addMethod(writeColumns(columns)).addMethod(readColumns(columns));
        }
    }

    private static CodeBlock entry(SerializedColumn column) {
        var enumType = column.enumType();
        return CodeBlock.of(
                "new $T($S, $T.$L, $L, $L)",
                Names.SERIALIZED_FIELD,
                column.member().name(),
                Names.FIELD_KIND,
                column.kind(),
                column.member().index(),
                enumType == null ? CodeBlock.of("null") : CodeBlock.of("$S", enumType));
    }

    private static Method enumConstants(List<SerializedColumn> columns) {
        var cases = CodeBlock.newBuilder().add("return switch (column) {\n").indent();
        columns.stream()
                .filter(column -> column.kind().equals("ENUM"))
                .forEach(column -> cases.add(
                        "case $L -> $T.values();\n",
                        column.member().index(),
                        column.member().column().creation()));
        cases.add("default -> throw new $T($S + column);\n", IllegalArgumentException.class, "Not an enum column: ")
                .unindent()
                .add("};\n");
        return Method.newBuilder("enumConstants")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ArrayTypeName.of(ParameterizedTypeName.of(ENUM, WildcardTypeName.unbounded())))
                .addParameter(PrimitiveTypeName.INT, "column")
                .addCode(cases.build())
                .build();
    }

    private static Method writeColumns(List<SerializedColumn> columns) {
        var method = codec("writeColumns").addParameter(DataOutput.class, "out");
        addRange(method);
        for (var column : columns) {
            var local = "c" + column.member().index();
            method.addStatement(fetch(column, local));
            var write = switch (column.kind()) {
                case "STRING" -> CodeBlock.of("$T.writeString(out, $L[row])", Names.SNAPSHOTS, local);
                case "ENUM" -> CodeBlock.of("$T.writeEnum(out, $L[row])", Names.SNAPSHOTS, local);
                default -> CodeBlock.of("out.write$L($L[row])", primitive(column), local);
            };
            method.beginControlFlow("for (int row = from; row < to; row++)")
                    .addStatement(write)
                    .endControlFlow();
        }
        return method.build();
    }

    private static Method readColumns(List<SerializedColumn> columns) {
        var method = codec("readColumns").addParameter(Names.SNAPSHOT_INPUT, "in");
        addRange(method);
        if (columns.stream().anyMatch(column -> !isReference(column))) {
            method.addStatement("$T data = in.data()", DataInput.class);
        }
        for (var column : columns) {
            var local = "c" + column.member().index();
            method.addStatement(fetch(column, local));
            var read = switch (column.kind()) {
                case "STRING" -> CodeBlock.of("$L[row] = in.readString()", local);
                case "ENUM" ->
                    CodeBlock.of(
                            "$L[row] = ($T) in.readEnum($L)",
                            local,
                            column.member().column().creation(),
                            column.member().index());
                default -> CodeBlock.of("$L[row] = data.read$L()", local, primitive(column));
            };
            method.beginControlFlow("for (int row = from; row < to; row++)")
                    .addStatement(read)
                    .endControlFlow();
        }
        return method.build();
    }

    // The signature both codec methods share but their first parameter, which the caller adds before the range.
    private static Method.Builder codec(String name) {
        return Method.newBuilder(name)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addException(IOException.class);
    }

    private static void addRange(Method.Builder method) {
        method.addParameter(Names.TABLE, "table")
                .addParameter(PrimitiveTypeName.INT, "first")
                .addParameter(PrimitiveTypeName.INT, "from")
                .addParameter(PrimitiveTypeName.INT, "to");
    }

    // The local holding a column: the typed array Milestone 1's newReferenceColumn created for a String or enum
    // column, a checked cast; the primitive array for any other.
    private static CodeBlock fetch(SerializedColumn column, String local) {
        var member = column.member();
        var index = member.index() == 0 ? CodeBlock.of("first") : CodeBlock.of("first + $L", member.index());
        if (isReference(column)) {
            TypeName array = member.column().creationType();
            return CodeBlock.of("$T $L = ($T) table.references($L)", array, local, array, index);
        }
        return CodeBlock.of(
                "$T $L = table.$L($L)",
                member.column().creationType(),
                local,
                member.column().kind().accessor(),
                index);
    }

    private static boolean isReference(SerializedColumn column) {
        return column.kind().equals("STRING") || column.kind().equals("ENUM");
    }

    // The DataInput and DataOutput method suffix of a primitive column: Long for an entity reference.
    private static String primitive(SerializedColumn column) {
        var name = column.kind().equals("ENTITY_REF") ? "LONG" : column.kind();
        return name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT);
    }
}
