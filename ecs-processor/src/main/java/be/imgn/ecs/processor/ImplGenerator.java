package be.imgn.ecs.processor;

import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.source.Annotation;
import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.CodeBlock;
import be.imgn.gaia.processing.source.JavaFile;
import be.imgn.gaia.processing.source.Method;
import be.imgn.gaia.processing.source.PrimitiveTypeName;
import be.imgn.gaia.processing.source.Type;
import be.imgn.gaia.processing.source.TypeName;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.UndeclaredThrowableException;
import java.util.List;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Types;
import org.jspecify.annotations.Nullable;

/// Generates `$C$$Impl`: the component's implementation over the columns of a table, which systems place on a row,
/// and whose detached instances, on their own one-row columns, are the component's values; with the value copies
/// between any instance of the component and a row, `$copyIn` and `$copyOut`, and `$copyTo`, the copy of the
/// attached row into any instance, through which a store reads the row of a cursor. A data component also gets the
/// comparisons change detection stamps by: `$snapshot`, `$storeChanged` and `$accessorsChanged` for systems, and
/// `$copyInChanged` for stores. A relationship's target is written by adds only: `$store`, `$storeChanged` and
/// `$copyInChanged` leave it out, and a relationship gets `$copyInBack`, the store's write without it.
final class ImplGenerator {

    private static final String ROW = "$row";
    private static final String CHANGED = "$changed";

    private final Types types;

    ImplGenerator(Types types) {
        this.types = types;
    }

    /// Returns the source of `$C$$Impl` for a component.
    JavaFile generate(ComponentModel model) {
        var component = model.element();
        // The member types $C$$Impl inherits hide the types of the same simple name that generated code uses.
        var type = Type.newClassBuilder(model.impl())
                .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .avoidClashesWithNestedClasses(component);
        if (component.getKind() == ElementKind.INTERFACE) {
            type.addSuperinterface(model.type());
        } else {
            type.superclass(model.type());
        }
        addHandles(type, model);
        for (var member : model.members()) {
            type.addField(member.column().fieldType(), column(member), Modifier.PRIVATE);
        }
        for (var member : model.members()) {
            if (member instanceof AccessorMember) {
                // A reference accessor may return null, so its saved value may be null.
                var saved = member.column().element();
                if (member.column().kind() == ColumnKind.REFERENCE) {
                    saved = saved.annotated(List.of(Annotation.of(Names.NULLABLE_TYPE)));
                }
                type.addField(saved, snapshotName(member), Modifier.PRIVATE);
            }
        }
        // A tag has no column to place on a row, so its row is never read.
        var row = Method.newBuilder(ROW).addModifiers(Modifier.PUBLIC).addParameter(PrimitiveTypeName.INT, "row");
        if (!model.isTag()) {
            type.addField(PrimitiveTypeName.INT, ROW, Modifier.PRIVATE);
            row.addStatement("$L = row", ROW);
        }
        type.addMethod(constructor(model))
                .addMethod(attach(model, Names.TABLE, "table"))
                .addMethod(attach(model, Names.COLUMNS, "columns"))
                .addMethod(row.build());
        for (var member : model.members()) {
            if (member instanceof AccessorMember accessor) {
                addAccessors(type, component, accessor);
            }
        }
        type.addMethod(load(model)).addMethod(store(model));
        if (!model.isTag()) {
            type.addMethod(snapshot(model)).addMethod(storeChanged(model)).addMethod(accessorsChanged(model));
        }
        addCopiesIn(type, model);
        type.addMethod(copyOut(model)).addMethod(copyTo(model));
        for (var member : model.members()) {
            if (member.column().view()) {
                type.addMethod(view(member));
            }
        }
        return JavaFile.newBuilder(model.impl().packageName(), type.build()).build();
    }

    private void addHandles(Type.Builder type, ComponentModel model) {
        var initializer = CodeBlock.newBuilder();
        for (var member : model.members()) {
            if (member instanceof FieldMember field && field.handle()) {
                type.addField(VarHandle.class, handle(member), Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL);
                var declaring = ClassName.of(field.declaring());
                initializer.addStatement(
                        "$L = $T.privateLookupIn($T.class, $T.lookup()).findVarHandle($T.class, $S, $T.class)",
                        handle(member),
                        MethodHandles.class,
                        declaring,
                        MethodHandles.class,
                        declaring,
                        field.name(),
                        TypeNames.rawForm(field.field().asType(), types));
            } else if (member instanceof AccessorMember accessor && accessor.handles()) {
                addMethodHandle(
                        type,
                        initializer,
                        getter(member),
                        accessor.getter(),
                        accessor.getter().getReturnType());
                addMethodHandle(type, initializer, setter(member), accessor.setter(), null);
            }
        }
        if (!initializer.isEmpty()) {
            type.addStaticBlock(CodeBlock.newBuilder()
                    .beginControlFlow("try")
                    .add(initializer.build())
                    .nextControlFlow("catch ($T e)", ReflectiveOperationException.class)
                    .addStatement("throw new $T(e)", ExceptionInInitializerError.class)
                    .endControlFlow()
                    .build());
        }
    }

    // A getter's handle has its return type; a setter's (returnType null) returns void and takes its parameter.
    private void addMethodHandle(
            Type.Builder type,
            CodeBlock.Builder initializer,
            String name,
            ExecutableElement method,
            @Nullable TypeMirror returnType) {
        type.addField(MethodHandle.class, name, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL);
        var declaring = ClassName.of(MoreElements.enclosingType(method).orElseThrow());
        var methodType = returnType != null
                ? CodeBlock.of("$T.methodType($T.class)", MethodType.class, TypeNames.rawForm(returnType, types))
                : CodeBlock.of(
                        "$T.methodType(void.class, $T.class)",
                        MethodType.class,
                        TypeNames.rawForm(method.getParameters().getFirst().asType(), types));
        initializer.addStatement(
                "$L = $T.privateLookupIn($T.class, $T.lookup()).findVirtual($T.class, $S, $L)",
                name,
                MethodHandles.class,
                declaring,
                MethodHandles.class,
                declaring,
                method.getSimpleName().toString(),
                methodType);
    }

    // $copyIn, and for a relationship $copyInBack; for a data component $copyInChanged.
    private void addCopiesIn(Type.Builder type, ComponentModel model) {
        type.addMethod(copyIn(model));
        if (model.relation() != null) {
            type.addMethod(copyInBack(model));
        }
        if (!model.isTag()) {
            type.addMethod(copyInChanged(model));
        }
    }

    // JEP 513: the columns are assigned before super(...), so that setters the component's constructor calls work.
    private static Method constructor(ComponentModel model) {
        var constructor = Method.newConstructorBuilder().addModifiers(Modifier.PUBLIC);
        for (var member : model.members()) {
            var column = member.column();
            var array = TypeNames.newArray(column.view() ? column.creationType() : column.fieldType(), "1");
            constructor.addStatement("$L = $L", column(member), viewed(member, array));
        }
        return constructor
                .addStatement("super($L)", CodeBlock.join(model.constructorArguments(), ", "))
                .build();
    }

    // The columns of a table, or of a holder of its arrays (TABLE or COLUMNS, named source), from its first column.
    private static Method attach(ComponentModel model, ClassName sourceType, String source) {
        var attach = Method.newBuilder("$attach")
                .addModifiers(Modifier.PUBLIC)
                .addParameter(sourceType, source)
                .addParameter(PrimitiveTypeName.INT, "first");
        for (var member : model.members()) {
            var column = member.column();
            var fetched = CodeBlock.of("$L.$L($L)", source, column.kind().accessor(), index(member));
            if (column.view()) {
                fetched = viewed(member, fetched);
            } else if (column.kind() == ColumnKind.REFERENCE
                    && !column.element().equals(ClassName.OBJECT)) {
                fetched = CodeBlock.of("($T) $L", column.fieldType(), fetched);
            }
            attach.addStatement("$L = $L", column(member), fetched);
        }
        return attach.build();
    }

    private void addAccessors(Type.Builder type, TypeElement component, AccessorMember accessor) {
        var container = (DeclaredType) component.asType();
        type.addMethod(Method.overriding(accessor.getter(), container, types)
                .addStatement("return $L[$L]", column(accessor), ROW)
                .build());
        var parameter =
                accessor.setter().getParameters().getFirst().getSimpleName().toString();
        // A parameter named with a leading $ could hide a generated field.
        var self = parameter.startsWith("$") ? "this." : "";
        type.addMethod(Method.overriding(accessor.setter(), container, types)
                .addStatement("$L$L[$L$L] = $L", self, column(accessor), self, ROW, parameter)
                .build());
    }

    private Method load(ComponentModel model) {
        var load = Method.newBuilder("$load").addModifiers(Modifier.PUBLIC);
        for (var member : model.members()) {
            if (member instanceof FieldMember field) {
                var value = CodeBlock.of("$L[$L]", column(field), ROW);
                if (field.handle()) {
                    var erased = erased(field);
                    var argument =
                            erased.equals(field.column().element()) ? value : CodeBlock.of("($T) $L", erased, value);
                    load.addStatement(
                            "$L.set($L, $L)", handle(field), receiver(field.declaring(), "this", null), argument);
                } else {
                    load.addStatement("$L = $L", field.name(), value);
                }
            }
        }
        return load.build();
    }

    private Method store(ComponentModel model) {
        var store = Method.newBuilder("$store").addModifiers(Modifier.PUBLIC);
        for (var member : model.members()) {
            if (member instanceof FieldMember field && !model.isTarget(field)) {
                var value = field.handle()
                        ? get(field, receiver(field.declaring(), "this", null), true)
                        : CodeBlock.of("$L", field.name());
                var cell = CodeBlock.of("$L[$L]", column(field), ROW);
                if (field.column().kind() == ColumnKind.REFERENCE) {
                    // An unchanged reference is not written back, which would cost a GC write barrier.
                    var local = "$v" + field.index();
                    store.addStatement("$T $L = $L", field.column().element(), local, value)
                            .beginControlFlow("if ($L != $L)", cell, local)
                            .addStatement("$L = $L", cell, local)
                            .endControlFlow();
                } else {
                    store.addStatement("$L = $L", cell, value);
                }
            }
        }
        return store.build();
    }

    private Method copyIn(ComponentModel model) {
        return copyIn(model, "$copyIn", true);
    }

    private Method copyIn(ComponentModel model, String name, boolean target) {
        var body = CodeBlock.newBuilder();
        boolean throwing = false;
        for (var member : model.members()) {
            if (!target && model.isTarget(member)) {
                continue;
            }
            throwing |= throwing(member);
            body.addStatement("$L = $L", cell(member), valueOf(model, member));
        }
        var copyIn = Method.newBuilder(name)
                .addModifiers(Modifier.STATIC)
                .addParameter(ClassName.of(model.element()), "value")
                .addParameter(Names.TABLE, "table")
                .addParameter(PrimitiveTypeName.INT, "first")
                .addParameter(PrimitiveTypeName.INT, "row");
        return withBody(copyIn, body.build(), throwing);
    }

    // $copyIn without the target of a relationship, which a store's write leaves as it is: only adds set it.
    private Method copyInBack(ComponentModel model) {
        return copyIn(model, "$copyInBack", false);
    }

    // $copyIn that compares each member's bits with its cell first, writes only the members that differ, and tells
    // whether any did: a store's write to a table that tracks the component stamps only a change. Every member is read
    // before any cell is written, so a getter that throws leaves the row as it was, unchanged and unstamped.
    private Method copyInChanged(ComponentModel model) {
        var body = CodeBlock.newBuilder().addStatement("var $L = false", CHANGED);
        boolean throwing = false;
        for (var member : model.members()) {
            if (model.isTarget(member)) {
                continue;
            }
            throwing |= throwing(member);
            body.addStatement("var $L = $L", "$v" + member.index(), valueOf(model, member));
        }
        for (var member : model.members()) {
            if (model.isTarget(member)) {
                continue;
            }
            var cells = "$c" + member.index();
            var value = "$v" + member.index();
            body.addStatement(
                            "var $L = table.$L($L)",
                            cells,
                            member.column().kind().accessor(),
                            index(member))
                    .beginControlFlow(
                            "if ($L)", differs(member, CodeBlock.of("$L[row]", cells), CodeBlock.of("$L", value)))
                    .addStatement("$L[row] = $L", cells, value)
                    .addStatement("$L = true", CHANGED)
                    .endControlFlow();
        }
        body.addStatement("return $L", CHANGED);
        var copyIn = Method.newBuilder("$copyInChanged")
                .addModifiers(Modifier.STATIC)
                .returns(PrimitiveTypeName.BOOLEAN)
                .addParameter(ClassName.of(model.element()), "value")
                .addParameter(Names.TABLE, "table")
                .addParameter(PrimitiveTypeName.INT, "first")
                .addParameter(PrimitiveTypeName.INT, "row");
        return withBody(copyIn, body.build(), throwing);
    }

    // A member's value read from a value of the component, `value`, as the value copies into a row read it.
    private CodeBlock valueOf(ComponentModel model, Member member) {
        if (member instanceof FieldMember field) {
            return field.handle()
                    ? get(field, receiver(field.declaring(), "value", model.element()), false)
                    : CodeBlock.of("value.$L", field.name());
        }
        if (member instanceof AccessorMember accessor && accessor.handles()) {
            return CodeBlock.of(
                    "($T) $L.invokeExact($L)",
                    TypeNames.wildcardForm(accessor.getter().getReturnType(), types),
                    getter(member),
                    receiver(MoreElements.enclosingType(accessor.getter()).orElseThrow(), "value", model.element()));
        }
        return CodeBlock.of("value.$L()", member.name());
    }

    // Whether reading a member from a value calls a MethodHandle, which declares Throwable.
    private static boolean throwing(Member member) {
        return member instanceof AccessorMember accessor && accessor.handles();
    }

    // Saves the cells of the accessor members at the current row, before a system call, for $storeChanged.
    private static Method snapshot(ComponentModel model) {
        var snapshot = Method.newBuilder("$snapshot").addModifiers(Modifier.PUBLIC);
        for (var member : model.members()) {
            if (member instanceof AccessorMember) {
                snapshot.addStatement("$L = $L[$L]", snapshotName(member), column(member), ROW);
            }
        }
        return snapshot.build();
    }

    // $store that tells whether any member's bits changed: a field member is compared with its cell, then stored if it
    // differs; an accessor member, whose setter wrote its cell already, is compared with the snapshot.
    private CodeBlock storeChangedBody(ComponentModel model) {
        var body = CodeBlock.newBuilder().addStatement("var $L = false", CHANGED);
        for (var member : model.members()) {
            if (model.isTarget(member)) {
                continue;
            }
            var cell = CodeBlock.of("$L[$L]", column(member), ROW);
            if (member instanceof FieldMember field) {
                var value = field.handle()
                        ? get(field, receiver(field.declaring(), "this", null), true)
                        : CodeBlock.of("$L", field.name());
                var local = "$v" + field.index();
                body.addStatement("$T $L = $L", field.column().element(), local, value)
                        .beginControlFlow("if ($L)", differs(member, cell, CodeBlock.of("$L", local)))
                        .addStatement("$L = $L", cell, local)
                        .addStatement("$L = true", CHANGED)
                        .endControlFlow();
            } else {
                body.beginControlFlow("if ($L)", differs(member, cell, CodeBlock.of("$L", snapshotName(member))))
                        .addStatement("$L = true", CHANGED)
                        .endControlFlow();
            }
        }
        return body.addStatement("return $L", CHANGED).build();
    }

    private Method storeChanged(ComponentModel model) {
        return Method.newBuilder("$storeChanged")
                .addModifiers(Modifier.PUBLIC)
                .returns(PrimitiveTypeName.BOOLEAN)
                .addCode(storeChangedBody(model))
                .build();
    }

    // Whether an accessor member's cell differs from the snapshot: the writes a system made through setters before it
    // threw, which persist.
    private static Method accessorsChanged(ComponentModel model) {
        var conditions = model.members().stream()
                .filter(AccessorMember.class::isInstance)
                .map(member -> differs(
                        member, CodeBlock.of("$L[$L]", column(member), ROW), CodeBlock.of("$L", snapshotName(member))))
                .toList();
        return Method.newBuilder("$accessorsChanged")
                .addModifiers(Modifier.PUBLIC)
                .returns(PrimitiveTypeName.BOOLEAN)
                .addStatement(
                        "return $L", conditions.isEmpty() ? CodeBlock.of("false") : CodeBlock.join(conditions, " || "))
                .build();
    }

    // Whether two values of a member differ: floats and doubles by their raw bits, so that -0.0 and 0.0, and two NaN
    // payloads, differ; other primitives by value; references and enums by identity.
    private static CodeBlock differs(Member member, CodeBlock first, CodeBlock second) {
        return switch (member.column().kind()) {
            case FLOAT ->
                CodeBlock.of(
                        "$T.floatToRawIntBits($L) != $T.floatToRawIntBits($L)",
                        Float.class,
                        first,
                        Float.class,
                        second);
            case DOUBLE ->
                CodeBlock.of(
                        "$T.doubleToRawLongBits($L) != $T.doubleToRawLongBits($L)",
                        Double.class,
                        first,
                        Double.class,
                        second);
            default -> CodeBlock.of("$L != $L", first, second);
        };
    }

    // The mirror of $copyIn: a row's cells written into a value through the component's own setters and fields.
    private Method copyOut(ComponentModel model) {
        var body = CodeBlock.newBuilder();
        boolean throwing = false;
        for (var member : model.members()) {
            var cell = cell(member);
            switch (member) {
                case FieldMember field
                when field.handle() -> {
                    var erased = erased(field);
                    // As in $load, the value is cast to the erasure of the field's type, unless that is Object.
                    var value = field.column().kind() != ColumnKind.REFERENCE || erased.equals(ClassName.OBJECT)
                            ? cell
                            : CodeBlock.of("($T) $L", erased, cell);
                    body.addStatement(
                            "$L.set($L, $L)",
                            handle(field),
                            receiver(field.declaring(), "into", model.element()),
                            value);
                }
                case FieldMember field -> body.addStatement("into.$L = $L", field.name(), typed(field, cell));
                case AccessorMember accessor
                when accessor.handles() -> {
                    throwing = true;
                    var parameter = accessor.setter().getParameters().getFirst().asType();
                    var erased = TypeNames.wildcardForm(parameter, types);
                    // invokeExact needs the exact types of the handle: the declaring class and the erased parameter
                    // type.
                    var value = member.column().kind() != ColumnKind.REFERENCE || erased.equals(ClassName.OBJECT)
                            ? cell
                            : CodeBlock.of("($T) $L", erased, cell);
                    body.addStatement(
                            "$L.invokeExact($L, $L)",
                            setter(member),
                            receiver(
                                    MoreElements.enclosingType(accessor.setter())
                                            .orElseThrow(),
                                    "into",
                                    model.element()),
                            value);
                }
                default -> body.addStatement("into.$L($L)", member.name(), typed(member, cell));
            }
        }
        var copyOut = Method.newBuilder("$copyOut")
                .addModifiers(Modifier.STATIC)
                .addParameter(Names.TABLE, "table")
                .addParameter(PrimitiveTypeName.INT, "first")
                .addParameter(PrimitiveTypeName.INT, "row")
                .addParameter(ClassName.of(model.element()), "into");
        return withBody(copyOut, body.build(), throwing);
    }

    // $copyOut from the attached columns' current row, for a store reading through a cursor: the columns are already
    // typed, so a cell needs a cast only where the exact type of a handle call differs from the column's.
    private Method copyTo(ComponentModel model) {
        var body = CodeBlock.newBuilder();
        boolean throwing = false;
        for (var member : model.members()) {
            var cell = CodeBlock.of("$L[$L]", column(member), ROW);
            var element = member.column().element();
            switch (member) {
                case FieldMember field
                when field.handle() -> {
                    var erased = erased(field);
                    var value = erased.equals(element) ? cell : CodeBlock.of("($T) $L", erased, cell);
                    body.addStatement(
                            "$L.set($L, $L)",
                            handle(field),
                            receiver(field.declaring(), "into", model.element()),
                            value);
                }
                case FieldMember field -> body.addStatement("into.$L = $L", field.name(), cell);
                case AccessorMember accessor
                when accessor.handles() -> {
                    throwing = true;
                    var erased = TypeNames.wildcardForm(
                            accessor.setter().getParameters().getFirst().asType(), types);
                    var value = erased.equals(element) ? cell : CodeBlock.of("($T) $L", erased, cell);
                    body.addStatement(
                            "$L.invokeExact($L, $L)",
                            setter(member),
                            receiver(
                                    MoreElements.enclosingType(accessor.setter())
                                            .orElseThrow(),
                                    "into",
                                    model.element()),
                            value);
                }
                default -> body.addStatement("into.$L($L)", member.name(), cell);
            }
        }
        var copyTo = Method.newBuilder("$copyTo")
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ClassName.of(model.element()), "into");
        return withBody(copyTo, body.build(), throwing);
    }

    // The cell of a member in a table's row, as $copyIn and $copyOut name it.
    private static CodeBlock cell(Member member) {
        return CodeBlock.of("table.$L($L)[row]", member.column().kind().accessor(), index(member));
    }

    // A cell read with the member's type: through the typed view of a column whose type is not reifiable, else cast
    // from Object to the column's element type, except where that is Object.
    private static CodeBlock typed(Member member, CodeBlock cell) {
        var column = member.column();
        if (column.kind() != ColumnKind.REFERENCE) {
            return cell;
        }
        if (column.view()) {
            return CodeBlock.of(
                    "$L(table.$L($L))[row]",
                    viewName(member.index()),
                    column.kind().accessor(),
                    index(member));
        }
        return column.element().equals(ClassName.OBJECT) ? cell : CodeBlock.of("($T) $L", column.element(), cell);
    }

    // invokeExact declares Throwable, which a copy calling MethodHandles (throwing) must catch; an accessor throws only
    // unchecked exceptions, which are rethrown as they are.
    private static Method withBody(Method.Builder method, CodeBlock body, boolean throwing) {
        if (!throwing) {
            return method.addCode(body).build();
        }
        return method.beginControlFlow("try")
                .addCode(body)
                .nextControlFlow("catch ($T | $T e)", RuntimeException.class, Error.class)
                .addStatement("throw e")
                .nextControlFlow("catch ($T e)", Throwable.class)
                .addStatement("throw new $T(e)", UndeclaredThrowableException.class)
                .endControlFlow()
                .build();
    }

    private static Method view(Member member) {
        return Method.newBuilder(viewName(member.index()))
                .addAnnotation(Annotation.newBuilder(SuppressWarnings.class)
                        .addMember("value", "$S", "unchecked")
                        .build())
                .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(member.column().fieldType())
                .addParameter(Object[].class, "column")
                .addStatement("return ($T) column", member.column().fieldType())
                .build();
    }

    // The handle's exact call: the receiver cast to the declaring class, the result cast to the erasure of the field's
    // declared type, then to the column's element type where that differs (a field typed by a type variable).
    private CodeBlock get(FieldMember field, CodeBlock receiver, boolean toElement) {
        var erased = erased(field);
        var call = CodeBlock.of("($T) $L.get($L)", erased, handle(field), receiver);
        var element = field.column().element();
        return toElement && !erased.equals(element) ? CodeBlock.of("($T) $L", element, call) : call;
    }

    private TypeName erased(FieldMember field) {
        return TypeNames.wildcardForm(field.field().asType(), types);
    }

    // The receiver of a handle call, cast to the declaring class: except a target already of that type (the copy's
    // value when the class is the component itself), since javac reports a cast to an expression's own type as
    // redundant.
    private CodeBlock receiver(TypeElement declaring, String target, @Nullable TypeElement targetType) {
        if (declaring.equals(targetType)) {
            return CodeBlock.of("$L", target);
        }
        return CodeBlock.of("($T) $L", TypeNames.wildcardForm(declaring.asType(), types), target);
    }

    private static CodeBlock viewed(Member member, CodeBlock array) {
        return member.column().view() ? CodeBlock.of("$L($L)", viewName(member.index()), array) : array;
    }

    private static String index(Member member) {
        return member.index() == 0 ? "first" : "first + " + member.index();
    }

    private static String column(Member member) {
        return "$c" + member.index();
    }

    private static String handle(Member member) {
        return "$h" + member.index();
    }

    private static String getter(Member member) {
        return "$get" + member.index();
    }

    private static String setter(Member member) {
        return "$set" + member.index();
    }

    private static String snapshotName(Member member) {
        return "$s" + member.index();
    }

    private static String viewName(int index) {
        return "$view" + index;
    }
}
