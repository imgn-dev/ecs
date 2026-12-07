package be.imgn.ecs.processor;

import be.imgn.gaia.processing.source.Annotation;
import be.imgn.gaia.processing.source.CodeBlock;
import be.imgn.gaia.processing.source.Field;
import be.imgn.gaia.processing.source.JavaFile;
import be.imgn.gaia.processing.source.Method;
import be.imgn.gaia.processing.source.ParameterizedTypeName;
import be.imgn.gaia.processing.source.PrimitiveTypeName;
import be.imgn.gaia.processing.source.Type;
import be.imgn.gaia.processing.source.WildcardTypeName;
import java.util.List;
import javax.lang.model.element.Modifier;

/// Generates `$C$$Component`, the descriptor of a component that inject contributes to the runtime's set of
/// descriptors: its layout and layout hash, its default values, the copies of a value into and out of a row, and its
/// world-owned store.
final class DescriptorGenerator {

    private DescriptorGenerator() {}

    /// Returns the source of `$C$$Component` for a component.
    static JavaFile generate(ComponentModel model) {
        var kinds = model.members().stream()
                .map(member ->
                        CodeBlock.of("$T.$L", Names.COLUMN_KIND, member.column().kind()))
                .toList();
        var constructorArguments = CodeBlock.newBuilder().add("$T.class", model.type());
        if (model.hasEntityRefs()) {
            constructorArguments.add(", $L", referenceArguments(model, kinds));
        } else {
            kinds.forEach(kind -> constructorArguments.add(", $L", kind));
        }
        var type = Type.newClassBuilder(model.descriptor())
                .addAnnotation(Annotation.newBuilder(Names.INTO_SET)
                        .addMember("value", "$T.class", Names.COMPONENT_DESCRIPTOR)
                        .build())
                .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .superclass(Names.COMPONENT_DESCRIPTOR)
                .addField(Field.newBuilder(String.class, "LAYOUT", Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
                        .initializer("$S", model.layout())
                        .build())
                .addMethod(Method.newConstructorBuilder()
                        .addAnnotation(Names.INJECT)
                        .addModifiers(Modifier.PUBLIC)
                        .addStatement("super($L)", constructorArguments.build())
                        .build())
                .addMethod(newValue(model))
                .addMethod(Method.newBuilder("copyIn")
                        .addAnnotation(Override.class)
                        .addModifiers(Modifier.PUBLIC)
                        .addParameter(Object.class, "value")
                        .addParameter(Names.TABLE, "table")
                        .addParameter(PrimitiveTypeName.INT, "column")
                        .addParameter(PrimitiveTypeName.INT, "row")
                        .addStatement("$T.$$copyIn(($T) value, table, column, row)", model.impl(), model.type())
                        .build())
                .addMethod(Method.newBuilder("copyOut")
                        .addAnnotation(Override.class)
                        .addModifiers(Modifier.PUBLIC)
                        .addParameter(Names.TABLE, "table")
                        .addParameter(PrimitiveTypeName.INT, "column")
                        .addParameter(PrimitiveTypeName.INT, "row")
                        .addParameter(Object.class, "into")
                        .addStatement("$T.$$copyOut(table, column, row, ($T) into)", model.impl(), model.type())
                        .build())
                .addMethod(newReferenceColumn(model))
                .addMethod(Method.newBuilder("newStore")
                        .addAnnotation(Override.class)
                        .addModifiers(Modifier.PUBLIC)
                        .returns(ParameterizedTypeName.of(Names.STORE_TYPE, WildcardTypeName.unbounded()))
                        .addParameter(Names.STORE_SUPPORT, "support")
                        .addParameter(PrimitiveTypeName.INT, "componentId")
                        .addStatement("return new $T(support, componentId, false, null)", model.store())
                        .build());
        addLayoutHash(type, model);
        if (model.serialized()) {
            Serialization.addTo(type, model);
        }
        return JavaFile.newBuilder(model.descriptor().packageName(), type.build())
                .build();
    }

    // The layout hash, which engine build compares with the one each system and observer recorded.
    private static void addLayoutHash(Type.Builder type, ComponentModel model) {
        type.addField(Field.newBuilder(long.class, "LAYOUT_HASH", Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
                        .initializer("$L", LayoutHash.literal(model.layoutHash()))
                        .build())
                .addMethod(Method.newBuilder("layoutHash")
                        .addAnnotation(Override.class)
                        .addModifiers(Modifier.PUBLIC)
                        .returns(long.class)
                        .addStatement("return LAYOUT_HASH")
                        .build());
    }

    // The arguments of the constructor of a component with entity references: its column kinds, which columns hold
    // handles, and its relationship's target and policy, -1 and null for a component that is not a relationship.
    private static CodeBlock referenceArguments(ComponentModel model, List<CodeBlock> kinds) {
        var flags = model.members().stream()
                .map(member -> CodeBlock.of("$L", member.entityRef()))
                .toList();
        var relation = model.relation();
        return CodeBlock.of(
                "new $T[] {$L}, new boolean[] {$L}, $L, $L",
                Names.COLUMN_KIND,
                CodeBlock.join(kinds, ", "),
                CodeBlock.join(flags, ", "),
                relation == null ? -1 : relation.target(),
                relation == null
                        ? CodeBlock.of("null")
                        : CodeBlock.of("$T.$L", Names.ON_TARGET_DESTROYED, relation.onTargetDestroyed()));
    }

    // A constructor called with zero values may reject them: the world creates a default value when it is built, so
    // that failure ends engine build, and the message tells the author how to fix the component.
    private static Method newValue(ComponentModel model) {
        var method = Method.newBuilder("newValue")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(Object.class);
        if (model.constructorArguments().isEmpty()) {
            return method.addStatement("return new $T()", model.impl()).build();
        }
        return method.beginControlFlow("try")
                .addStatement("return new $T()", model.impl())
                .nextControlFlow("catch ($T e)", RuntimeException.class)
                .addStatement(
                        "throw new $T($S + $T.class.getName() + $S + e + $S, e)",
                        IllegalStateException.class,
                        "Component ",
                        model.type(),
                        ": its constructor threw ",
                        " on the zero values (0, false, null) " + model.impl().simpleName()
                                + " passes it; add a non-private (for example protected) no-argument constructor"
                                + " that sets valid defaults")
                .endControlFlow()
                .build();
    }

    private static Method newReferenceColumn(ComponentModel model) {
        var method = Method.newBuilder("newReferenceColumn")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(Object[].class)
                .addParameter(PrimitiveTypeName.INT, "column")
                .addParameter(PrimitiveTypeName.INT, "capacity");
        var references = model.members().stream()
                .filter(member -> member.column().kind() == ColumnKind.REFERENCE)
                .toList();
        if (references.isEmpty()) {
            return method.addStatement(
                            "throw new $T($S + column)", IllegalArgumentException.class, "Not a reference column: ")
                    .build();
        }
        var cases = CodeBlock.newBuilder().add("return switch (column) {\n").indent();
        for (var member : references) {
            cases.add(
                    "case $L -> $L;\n",
                    member.index(),
                    TypeNames.newArray(member.column().creationType(), "capacity"));
        }
        cases.add("default -> throw new $T($S + column);\n", IllegalArgumentException.class, "Not a reference column: ")
                .unindent()
                .add("};\n");
        return method.addCode(cases.build()).build();
    }
}
