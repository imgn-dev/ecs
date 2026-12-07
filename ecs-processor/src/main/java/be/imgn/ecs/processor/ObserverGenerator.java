package be.imgn.ecs.processor;

import be.imgn.ecs.processor.Components.Generated;
import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.CodeBlock;
import be.imgn.gaia.processing.source.Field;
import be.imgn.gaia.processing.source.JavaFile;
import be.imgn.gaia.processing.source.Method;
import be.imgn.gaia.processing.source.PrimitiveTypeName;
import be.imgn.gaia.processing.source.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;

/// Generates `$Host$$method$$Observer`, the batch loop of one observer method over the entities of one event of one
/// round: one `$C$$Impl` per component parameter, attached to the batch's values table once per run of entities in the
/// same table, never per entity, and placed on each entity's row. The entities of the tables the observer's aspect does
/// not match are skipped, through the match flags read once per batch. A `@Nullable` component's presence is read from
/// the table the entity was matched in, once per run of entities from the same table: a removal batch's values all
/// live in its side table, whatever table each entity was captured from.
///
/// An observer that writes components or writable stores, or filters by change, takes a start at the top of the
/// batch, writes back and stamps as a system's stamping body does, raises the latest stamps of a run when the run
/// changes, and of the last run in a `finally`, which also ends the queries and the start, so a throwing batch still
/// advances the counter. Values are read once per batch.
final class ObserverGenerator {

    private ObserverGenerator() {}

    /// Returns the name of the observer class of an observer method.
    static ClassName name(ObserverModel observer) {
        return ClassName.generatedName(observer.method(), "Observer");
    }

    /// Returns the source of the observer class of an observer method.
    ///
    /// @param host the host class
    /// @param observer the observer method
    /// @param components what was generated for each component the observer takes
    static JavaFile generate(TypeElement host, ObserverModel observer, Map<TypeElement, Generated> components) {
        var name = name(observer);
        var hostType = ClassName.of(host);
        var type = Type.newClassBuilder(name)
                .addModifiers(Modifier.FINAL)
                .superclass(Names.GENERATED_OBSERVER)
                .addField(hostType, "host", Modifier.PRIVATE, Modifier.FINAL);
        var constructor = Method.newConstructorBuilder()
                .addParameter(Names.OBSERVER_INFO, "info")
                .addParameter(hostType, "host")
                .addStatement("super(info, host)")
                .addStatement("this.host = host");
        if (observer.takesWorld()) {
            type.addField(Names.WORLD_TYPE, "world", Modifier.PRIVATE, Modifier.FINAL);
            constructor.addParameter(Names.WORLD_TYPE, "world").addStatement("this.world = world");
        }
        var parameters = observer.components();
        for (int index = 0; index < parameters.size(); index++) {
            var impl =
                    SystemGenerator.generated(components, parameters.get(index)).impl();
            type.addField(PrimitiveTypeName.INT, "id" + index, Modifier.PRIVATE, Modifier.FINAL)
                    .addField(Field.newBuilder(impl, "c" + index, Modifier.PRIVATE, Modifier.FINAL)
                            .initializer("new $T()", impl)
                            .build());
            constructor
                    .addParameter(PrimitiveTypeName.INT, "id" + index)
                    .addStatement("this.id$L = id$L", index, index);
        }
        // The ids of the components the change filters name that are not parameters, numbered after the parameters'.
        for (int index = parameters.size();
                index < parameters.size() + observer.filterOnly().size();
                index++) {
            type.addField(PrimitiveTypeName.INT, "id" + index, Modifier.PRIVATE, Modifier.FINAL);
            constructor
                    .addParameter(PrimitiveTypeName.INT, "id" + index)
                    .addStatement("this.id$L = id$L", index, index);
        }
        SystemGenerator.addInputs(type, constructor, observer);
        type.addMethod(constructor.build()).addMethod(dispatch(observer, components));
        return JavaFile.newBuilder(name.packageName(), type.build()).build();
    }

    // The batch: the start, the values and the queries, then the loop over the batch's entities, in a try whose finally
    // raises the last run's latest stamps, ends the queries and ends the start.
    private static Method dispatch(ObserverModel observer, Map<TypeElement, Generated> components) {
        var dispatch = Method.newBuilder("dispatch")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(Names.EVENT_BATCH, "batch");
        open(dispatch, observer);
        var written = observer.written();
        var accessors = written.stream()
                .filter(parameter ->
                        SystemGenerator.generated(components, parameter).hasAccessors())
                .toList();
        locals(dispatch, observer, !accessors.isEmpty());
        var loop = loop(observer, components, !accessors.isEmpty());
        var queries = observer.queries();
        if (written.isEmpty() && queries.isEmpty() && !observer.begins()) {
            return dispatch.addCode(loop).build();
        }
        dispatch.beginControlFlow("try").addCode(loop);
        if (!accessors.isEmpty()) {
            // Accessor writes made before a throw persist: the current row is compared and stamped before rethrowing.
            dispatch.nextControlFlow("catch ($T failure)", Throwable.class);
            for (var parameter : accessors) {
                var index = SystemGenerator.index(observer, parameter);
                var guard = parameter.nullable() ? "p" + index + " && " : "";
                dispatch.beginControlFlow("if ($Lchanged$L != null && c$L.$$accessorsChanged())", guard, index, index)
                        .addStatement("changed$L[row] = start", index)
                        .addStatement("touched$L = true", index)
                        .endControlFlow();
            }
            dispatch.addStatement("throw failure");
        }
        dispatch.nextControlFlow("finally");
        raise(dispatch, observer);
        for (int index = 0; index < queries.size(); index++) {
            dispatch.addStatement("$T.end(q$L)", Names.QUERIES, index);
        }
        if (observer.begins()) {
            dispatch.addStatement("end()");
        }
        return dispatch.endControlFlow().build();
    }

    // The values read once, then the batch's start, its last start for a change filter, the start handed to each
    // writable store, the queries made usable and the match flags read once. The values come first: their null check
    // may throw, and nothing between begin() and the try may, or end() would be skipped.
    private static void open(Method.Builder dispatch, ObserverModel observer) {
        SystemGenerator.read(dispatch, observer);
        if (observer.begins()) {
            dispatch.addStatement("int start = begin()");
            if (observer.windowed()) {
                dispatch.addStatement("int since = since()");
            }
            var stores = observer.stores();
            for (int index = 0; index < stores.size(); index++) {
                if (!stores.get(index).read()) {
                    dispatch.addStatement("s$L.stamp(start)", index);
                }
            }
        }
        var queries = observer.queries();
        for (int index = 0; index < queries.size(); index++) {
            if (queries.get(index).aspect().filtered()) {
                dispatch.addStatement("$T.begin(q$L, since, start)", Names.QUERIES, index);
            } else {
                dispatch.addStatement("$T.begin(q$L)", Names.QUERIES, index);
            }
        }
        dispatch.addStatement("var matches = matches()");
    }

    // The locals the loop keeps across entities: the current table run, the presence of the @Nullable components and
    // the table it was read from, the stamp columns of the written components and of the change filters, the touched
    // flags and, for the catch, the current row.
    private static void locals(Method.Builder dispatch, ObserverModel observer, boolean row) {
        if (!perTable(observer)) {
            return;
        }
        dispatch.addStatement("$T current = null", Names.TABLE);
        var parameters = observer.components();
        if (parameters.stream().anyMatch(ComponentParameter::nullable)) {
            dispatch.addStatement("$T currentSource = null", Names.TABLE);
            for (int index = 0; index < parameters.size(); index++) {
                if (parameters.get(index).nullable()) {
                    dispatch.addStatement("boolean p$L = false", index);
                }
            }
        }
        for (var parameter : observer.written()) {
            var index = SystemGenerator.index(observer, parameter);
            dispatch.addStatement("int[] changed$L = null", index).addStatement("boolean touched$L = false", index);
        }
        var aspect = observer.aspect();
        for (int index = 0; index < aspect.changed().size(); index++) {
            dispatch.addStatement("int[] changedFilter$L = null", index);
        }
        for (int index = 0; index < aspect.added().size(); index++) {
            dispatch.addStatement("int[] addedFilter$L = null", index);
        }
        if (row) {
            dispatch.addStatement("int row = 0");
        }
    }

    // Whether the loop reads the batch's values table: the observer takes components or filters by change.
    private static boolean perTable(ObserverModel observer) {
        return !observer.components().isEmpty() || observer.aspect().filtered();
    }

    // The loop over the batch's entities.
    private static CodeBlock loop(ObserverModel observer, Map<TypeElement, Generated> components, boolean rowLocal) {
        var loop = CodeBlock.newBuilder()
                .beginControlFlow("for (int i = 0, n = batch.size(); i < n; i++)")
                .beginControlFlow("if (!matches[batch.tableId(i)])")
                .addStatement("continue")
                .endControlFlow();
        if (perTable(observer)) {
            run(loop, observer);
            presence(loop, observer);
            if (rowLocal) {
                loop.addStatement("row = batch.row(i)");
            } else {
                loop.addStatement("int row = batch.row(i)");
            }
            filter(loop, observer.aspect().changed().size(), "changedFilter");
            filter(loop, observer.aspect().added().size(), "addedFilter");
            place(loop, observer, components);
        }
        loop.addStatement(
                "host.$L($L)",
                observer.method().getSimpleName().toString(),
                SystemGenerator.arguments(observer, CodeBlock.of("batch.entity(i)")));
        for (int index = 0; index < observer.queries().size(); index++) {
            loop.addStatement("$T.reset(q$L)", Names.QUERIES, index);
        }
        writeBack(loop, observer, components);
        return loop.endControlFlow().build();
    }

    // A new run of entities in one values table: the previous run's latest stamps raised, the components attached to
    // the table's columns, a @Nullable one only where the table has it, and the stamp columns fetched.
    private static void run(CodeBlock.Builder loop, ObserverModel observer) {
        loop.addStatement("var table = batch.table(i)").beginControlFlow("if (table != current)");
        for (var parameter : observer.written()) {
            var index = SystemGenerator.index(observer, parameter);
            loop.beginControlFlow("if (touched$L && current != null)", index)
                    .addStatement("current.raiseLatestStamp(id$L, start)", index)
                    .addStatement("touched$L = false", index)
                    .endControlFlow();
        }
        loop.addStatement("current = table");
        var parameters = observer.components();
        for (int index = 0; index < parameters.size(); index++) {
            if (parameters.get(index).nullable()) {
                loop.addStatement("int f$L = table.column(id$L)", index, index)
                        .beginControlFlow("if (f$L >= 0)", index)
                        .addStatement("c$L.$$attach(table, f$L)", index, index)
                        .endControlFlow();
            } else {
                loop.addStatement("c$L.$$attach(table, table.column(id$L))", index, index);
            }
        }
        for (var parameter : observer.written()) {
            var index = SystemGenerator.index(observer, parameter);
            loop.addStatement("changed$L = table.changedStamps(id$L)", index, index);
        }
        var aspect = observer.aspect();
        for (int index = 0; index < aspect.changed().size(); index++) {
            loop.addStatement(
                    "changedFilter$L = table.changedStamps($L)",
                    index,
                    SystemGenerator.id(observer, aspect.changed().get(index)));
        }
        for (int index = 0; index < aspect.added().size(); index++) {
            loop.addStatement(
                    "addedFilter$L = table.addedStamps($L)",
                    index,
                    SystemGenerator.id(observer, aspect.added().get(index)));
        }
        loop.endControlFlow();
    }

    // The presence of each @Nullable component, read from the table the entity was matched in, once per run of
    // entities from the same table.
    private static void presence(CodeBlock.Builder loop, ObserverModel observer) {
        var parameters = observer.components();
        if (parameters.stream().noneMatch(ComponentParameter::nullable)) {
            return;
        }
        loop.addStatement("var source = batch.source(i)").beginControlFlow("if (source != currentSource)");
        loop.addStatement("currentSource = source");
        for (int index = 0; index < parameters.size(); index++) {
            if (parameters.get(index).nullable()) {
                loop.addStatement("p$L = source.column(id$L) >= 0", index, index);
            }
        }
        loop.endControlFlow();
    }

    // The test of one change filter on a row: whether one of its components' stamps lies in the window.
    private static void filter(CodeBlock.Builder loop, int size, String prefix) {
        if (size == 0) {
            return;
        }
        var within = new ArrayList<CodeBlock>();
        for (int index = 0; index < size; index++) {
            var test = CodeBlock.of(
                    "$L$L != null && $T.within($L$L[row], since, start)", prefix, index, Names.STAMPS, prefix, index);
            within.add(size == 1 ? test : CodeBlock.of("($L)", test));
        }
        loop.beginControlFlow("if (!($L))", CodeBlock.join(within, " || "))
                .addStatement("continue")
                .endControlFlow();
    }

    // The components placed on the row, the fields of those that have some loaded, and the accessor members of the
    // tracked written components saved for the comparison after the call.
    private static void place(CodeBlock.Builder loop, ObserverModel observer, Map<TypeElement, Generated> components) {
        var parameters = observer.components();
        for (int index = 0; index < parameters.size(); index++) {
            SystemGenerator.optional(loop, parameters.get(index), index, CodeBlock.of("c$L.$$row(row);\n", index));
        }
        for (int index = 0; index < parameters.size(); index++) {
            if (SystemGenerator.generated(components, parameters.get(index)).hasFields()) {
                SystemGenerator.optional(loop, parameters.get(index), index, CodeBlock.of("c$L.$$load();\n", index));
            }
        }
        for (var parameter : observer.written()) {
            if (SystemGenerator.generated(components, parameter).hasAccessors()) {
                var index = SystemGenerator.index(observer, parameter);
                SystemGenerator.optional(
                        loop,
                        parameter,
                        index,
                        CodeBlock.newBuilder()
                                .beginControlFlow("if (changed$L != null)", index)
                                .addStatement("c$L.$$snapshot()", index)
                                .endControlFlow()
                                .build());
            }
        }
    }

    // Each written component stored back where untracked, or compared and stamped with the start where tracked.
    private static void writeBack(
            CodeBlock.Builder loop, ObserverModel observer, Map<TypeElement, Generated> components) {
        for (var parameter : observer.written()) {
            var index = SystemGenerator.index(observer, parameter);
            var write = CodeBlock.newBuilder();
            if (SystemGenerator.generated(components, parameter).hasFields()) {
                write.beginControlFlow("if (changed$L == null)", index)
                        .addStatement("c$L.$$store()", index)
                        .nextControlFlow("else if (c$L.$$storeChanged())", index);
            } else {
                write.beginControlFlow("if (changed$L != null && c$L.$$storeChanged())", index, index);
            }
            write.addStatement("changed$L[row] = start", index)
                    .addStatement("touched$L = true", index)
                    .endControlFlow();
            SystemGenerator.optional(loop, parameter, index, write.build());
        }
    }

    // The latest stamps of the last run's written components, raised when the run wrote one.
    private static void raise(Method.Builder dispatch, ObserverModel observer) {
        for (var parameter : observer.written()) {
            var index = SystemGenerator.index(observer, parameter);
            dispatch.beginControlFlow("if (touched$L && current != null)", index)
                    .addStatement("current.raiseLatestStamp(id$L, start)", index)
                    .endControlFlow();
        }
    }

    /// Returns the components the generated observer takes ids for: its component parameters, then the components its
    /// change filters name that are not parameters.
    static List<TypeElement> idComponents(ObserverModel observer) {
        var named = new ArrayList<TypeElement>();
        observer.components().forEach(parameter -> named.add(parameter.component()));
        named.addAll(observer.filterOnly());
        return named;
    }
}
