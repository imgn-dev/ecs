package be.imgn.ecs.processor;

import be.imgn.ecs.processor.Components.Generated;
import be.imgn.ecs.processor.SystemParameter.CommandsParameter;
import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import be.imgn.ecs.processor.SystemParameter.DeltaParameter;
import be.imgn.ecs.processor.SystemParameter.EntityIdParameter;
import be.imgn.ecs.processor.SystemParameter.QueryParameter;
import be.imgn.ecs.processor.SystemParameter.StoreParameter;
import be.imgn.ecs.processor.SystemParameter.ValueParameter;
import be.imgn.ecs.processor.SystemParameter.WorldParameter;
import be.imgn.gaia.processing.source.Annotation;
import be.imgn.gaia.processing.source.ArrayTypeName;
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
import java.util.Objects;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;

/// Generates `$Host$$method$$System`, the loop of one system method over its matching tables: one `$C$$Impl` per
/// component parameter, attached once per table and placed once per row; a `@Nullable` one only on the tables that
/// have its component, through a presence local per table, and `null` elsewhere. The system's `Commands`, stores and
/// queries, created by the contribution, are passed to every call as they are; each query is usable during the run
/// only, and its pool of cursors is reset after every call. A no-entity system calls its method once per run; an
/// interval system runs behind a clamped accumulator, with the interval's amount as its delta. A provider stores its
/// method's return value into its value's slot on each run; a consumer reads each value once per run, after the
/// interval check, into a local, and checks a non-`@Nullable` reference one for `null`.
///
/// Change detection: a system that writes a component or a writable store, or filters by change, takes a start once
/// it knows it runs, after the interval check, and hands it to its writable stores. A system that writes components
/// without a change filter has two loop bodies, one per table: the plain one, the loop of a system that only reads,
/// where no written component is tracked, and the stamping one elsewhere, which compares each tracked written
/// component with what the row held and stamps a change with the start. A system with a change filter has the
/// stamping body only, which skips the tables whose latest stamps are not newer than the system's last start and the
/// rows whose stamps lie outside its window.
final class SystemGenerator {

    private static final String RUN_PLAIN = "runPlain";
    private static final String RUN_STAMPING = "runStamping";

    private SystemGenerator() {}

    /// Returns the name of the system class of a system method.
    static ClassName name(SystemModel system) {
        return ClassName.generatedName(system.method(), "System");
    }

    /// Returns the source of the system class of a system method.
    ///
    /// @param elements the element utilities, for the binary names a `@Parallel` system's worker instances use
    /// @param host the host class
    /// @param system the system method
    /// @param components what was generated for each component the system takes
    static JavaFile generate(
            Elements elements, TypeElement host, SystemModel system, Map<TypeElement, Generated> components) {
        var name = name(system);
        var hostType = ClassName.of(host);
        var type = Type.newClassBuilder(name)
                .addModifiers(Modifier.FINAL)
                .superclass(Names.GENERATED_SYSTEM)
                .addField(hostType, "host", Modifier.PRIVATE, Modifier.FINAL);
        var constructor = Method.newConstructorBuilder()
                .addParameter(Names.SYSTEM_INFO, "info")
                .addParameter(hostType, "host")
                .addStatement("super(info, host)")
                .addStatement("this.host = host");
        if (system.takesWorld()) {
            type.addField(Names.WORLD_TYPE, "world", Modifier.PRIVATE, Modifier.FINAL);
            constructor.addParameter(Names.WORLD_TYPE, "world").addStatement("this.world = world");
        }
        var parameters = system.components();
        for (int index = 0; index < parameters.size(); index++) {
            var impl = generated(components, parameters.get(index)).impl();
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
                index < parameters.size() + system.filterOnly().size();
                index++) {
            type.addField(PrimitiveTypeName.INT, "id" + index, Modifier.PRIVATE, Modifier.FINAL);
            constructor
                    .addParameter(PrimitiveTypeName.INT, "id" + index)
                    .addStatement("this.id$L = id$L", index, index);
        }
        addInputs(type, constructor, system);
        if (system.interval() > 0) {
            type.addField(PrimitiveTypeName.DOUBLE, "accumulator", Modifier.PRIVATE);
        }
        type.addMethod(constructor.build()).addMethod(run(system, components));
        if (stamping(system)) {
            if (!system.aspect().filtered() && !plainInline(system, components)) {
                type.addMethod(tableMethod(system, RUN_PLAIN, false)
                        .addCode(plain(system, components, Range.TABLE))
                        .build());
            }
            type.addMethod(tableMethod(system, RUN_STAMPING, true)
                    .addCode(stamped(system, components, Range.TABLE))
                    .build());
        }
        if (system.access().parallel()) {
            ParallelGenerator.add(elements, type, system, components);
        }
        return JavaFile.newBuilder(name.packageName(), type.build()).build();
    }

    /// Adds the fields and constructor parameters of a member's `Commands`, stores, queries and value slots, and of the
    /// slot of the value a system provides.
    static void addInputs(Type.Builder type, Method.Builder constructor, MemberModel system) {
        if (system.takesCommands()) {
            type.addField(Names.COMMANDS_TYPE, "commands", Modifier.PRIVATE, Modifier.FINAL);
            constructor.addParameter(Names.COMMANDS_TYPE, "commands").addStatement("this.commands = commands");
        }
        var stores = system.stores();
        for (int index = 0; index < stores.size(); index++) {
            var store = storeName(stores.get(index));
            type.addField(store, "s" + index, Modifier.PRIVATE, Modifier.FINAL);
            constructor.addParameter(store, "s" + index).addStatement("this.s$L = s$L", index, index);
        }
        var queries = system.queries().size();
        for (int index = 0; index < queries; index++) {
            type.addField(Names.QUERY_TYPE, "q" + index, Modifier.PRIVATE, Modifier.FINAL);
            constructor.addParameter(Names.QUERY_TYPE, "q" + index).addStatement("this.q$L = q$L", index, index);
        }
        var values = system.values();
        for (int index = 0; index < values.size(); index++) {
            var slot = values.get(index).value().slotType();
            type.addField(slot, "v" + index, Modifier.PRIVATE, Modifier.FINAL);
            constructor.addParameter(slot, "v" + index).addStatement("this.v$L = v$L", index, index);
        }
        var provision = system.provision();
        if (provision != null) {
            var slot = provision.value().slotType();
            type.addField(slot, "slot", Modifier.PRIVATE, Modifier.FINAL);
            constructor.addParameter(slot, "slot").addStatement("this.slot = slot");
        }
    }

    // Whether a per-entity system has the stamping body: it writes a component, or filters by change.
    static boolean stamping(SystemModel system) {
        return !system.noEntity()
                && (!system.written().isEmpty() || system.aspect().filtered());
    }

    // The queries become usable before the loop, are reset after each call, and become unusable after the loop, in a
    // finally, so that a system that throws leaves them unusable. A change-filtered query uses the system's window.
    private static Method run(SystemModel system, Map<TypeElement, Generated> components) {
        boolean interval = system.interval() > 0;
        var run = Method.newBuilder("run")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(PrimitiveTypeName.FLOAT, interval ? "tickDelta" : "delta");
        if (interval) {
            prelude(run, system, "return");
        }
        if (system.begins()) {
            begin(run, system);
        }
        read(run, system);
        CodeBlock body;
        if (system.noEntity()) {
            body = call(system);
        } else if (stamping(system)) {
            body = dispatch(system, components);
        } else {
            body = loop(system, components);
        }
        var queries = system.queries();
        if (queries.isEmpty()) {
            return run.addCode(body).build();
        }
        for (int index = 0; index < queries.size(); index++) {
            if (queries.get(index).aspect().filtered()) {
                run.addStatement("$T.begin(q$L, since, start)", Names.QUERIES, index);
            } else {
                run.addStatement("$T.begin(q$L)", Names.QUERIES, index);
            }
        }
        run.beginControlFlow("try").addCode(body).nextControlFlow("finally");
        for (int index = 0; index < queries.size(); index++) {
            run.addStatement("$T.end(q$L)", Names.QUERIES, index);
        }
        return run.endControlFlow().build();
    }

    // The system's start, its last start for a change filter, and the start handed to each writable store.
    private static void begin(Method.Builder run, SystemModel system) {
        run.addStatement("int start = begin()");
        if (system.windowed()) {
            run.addStatement("int since = since()");
        }
        var stores = system.stores();
        for (int index = 0; index < stores.size(); index++) {
            if (!stores.get(index).read()) {
                run.addStatement("s$L.stamp(start)", index);
            }
        }
    }

    // The clamped accumulator of an interval system: it gains the tick's delta, up to twice the amount, and the system
    // runs at most once per tick, when it holds the amount, with the amount as its delta.
    static void prelude(Method.Builder run, SystemModel system, String exit) {
        var amount = floatLiteral(system.interval());
        run.addStatement("accumulator = $T.min(accumulator + tickDelta, 2.0 * $L)", Math.class, amount)
                .beginControlFlow("if (accumulator < $L)", amount)
                .addStatement(exit)
                .endControlFlow()
                .addStatement("accumulator -= $L", amount);
        if (takesDelta(system)) {
            run.addStatement("float delta = $L", amount);
        }
    }

    static boolean takesDelta(SystemModel system) {
        return system.parameters().stream().anyMatch(DeltaParameter.class::isInstance);
    }

    /// Returns a `float` literal that reads back to the same value.
    static String floatLiteral(float value) {
        return Float.toString(value) + "f";
    }

    /// Reads each value a member consumes, once per run into a local, and checks a non-null reference one once.
    static void read(Method.Builder run, MemberModel system) {
        var values = system.values();
        for (int index = 0; index < values.size(); index++) {
            var parameter = values.get(index);
            run.addStatement("var value$L = v$L.get()", index, index);
            if (!parameter.nullable() && !parameter.value().type().getKind().isPrimitive()) {
                run.beginControlFlow("if (value$L == null)", index)
                        .addStatement(
                                "throw new $T($S)",
                                IllegalStateException.class,
                                "Value "
                                        + ClassName.of(parameter.value().annotation())
                                                .reflectionName()
                                        + " has not been provided, or its provider returned null: annotate the"
                                        + " parameter @Nullable, or tick the provider first")
                        .endControlFlow();
            }
        }
    }

    // A no-entity system: one call per run, whose return value a provider stores into its value's slot.
    private static CodeBlock call(SystemModel system) {
        var call = CodeBlock.of("host.$L($L)", system.method().getSimpleName().toString(), arguments(system));
        return system.provision() == null ? CodeBlock.of("$L;\n", call) : CodeBlock.of("slot.set($L);\n", call);
    }

    // The loop of a system that neither writes components nor filters by change: every table, inline.
    private static CodeBlock loop(SystemModel system, Map<TypeElement, Generated> components) {
        var loop = CodeBlock.newBuilder()
                .beginControlFlow("for (int t = 0, count = tableCount; t < count; t++)")
                .addStatement("var table = tables[t]")
                .addStatement("int n = table.size()")
                .beginControlFlow("if (n == 0)")
                .addStatement("continue")
                .endControlFlow();
        attach(loop, system);
        rows(loop, system, components, Range.TABLE);
        return loop.endControlFlow().build();
    }

    // The table loop of a system with the stamping body: a table is skipped unless a change filter may hold, else run
    // by one of the two bodies, the plain one where no written component is tracked. Where the plain body runs depends
    // on the components, as measured with C2: see plainInline.
    private static CodeBlock dispatch(SystemModel system, Map<TypeElement, Generated> components) {
        var loop = CodeBlock.newBuilder()
                .beginControlFlow("for (int t = 0, count = tableCount; t < count; t++)")
                .addStatement("var table = tables[t]");
        var aspect = system.aspect();
        if (!aspect.filtered()) {
            if (!plainInline(system, components)) {
                var untracked = system.written().stream()
                        .map(parameter -> CodeBlock.of("table.changedStamps(id$L) == null", index(system, parameter)))
                        .toList();
                return loop.beginControlFlow("if (table.size() == 0)")
                        .addStatement("continue")
                        .endControlFlow()
                        .beginControlFlow("if ($L)", CodeBlock.join(untracked, " && "))
                        .addStatement("$L(table$L)", RUN_PLAIN, tableArguments(system, false))
                        .nextControlFlow("else")
                        .addStatement("$L(table$L)", RUN_STAMPING, tableArguments(system, true))
                        .endControlFlow()
                        .endControlFlow()
                        .build();
            }
            var tracked = system.written().stream()
                    .map(parameter -> CodeBlock.of("table.changedStamps(id$L) != null", index(system, parameter)))
                    .toList();
            loop.addStatement("int n = table.size()")
                    .beginControlFlow("if (n == 0)")
                    .addStatement("continue")
                    .endControlFlow()
                    .beginControlFlow("if ($L)", CodeBlock.join(tracked, " || "))
                    .addStatement("$L(table$L)", RUN_STAMPING, tableArguments(system, true))
                    .addStatement("continue")
                    .endControlFlow();
            attach(loop, system);
            rows(loop, system, components, Range.TABLE);
            return loop.endControlFlow().build();
        }
        loop.beginControlFlow("if (table.size() == 0)").addStatement("continue").endControlFlow();
        for (var filter : List.of(aspect.changed(), aspect.added())) {
            if (filter.isEmpty()) {
                continue;
            }
            var newer = filter.stream()
                    .map(component ->
                            CodeBlock.of("$T.newer(table.latestStamp($L), since)", Names.STAMPS, id(system, component)))
                    .toList();
            loop.beginControlFlow("if (!($L))", CodeBlock.join(newer, " || "))
                    .addStatement("continue")
                    .endControlFlow();
        }
        return loop.addStatement("$L(table$L)", RUN_STAMPING, tableArguments(system, true))
                .endControlFlow()
                .build();
    }

    // Whether the plain body stays inline in run, exactly the loop of a system that only reads. With accessor
    // components
    // only, C2 compiles that loop about a tenth slower in a method of its own; with a field member, the cursor stores
    // C2 leaves in the row loop when the system is inlined into its group's tick sink out of it in a method of its own,
    // about 1.4 times faster.
    private static boolean plainInline(SystemModel system, Map<TypeElement, Generated> components) {
        return system.components().stream()
                .noneMatch(parameter -> generated(components, parameter).hasFields());
    }

    // A per-table body: a private method taking the table, the run's locals the call uses, and, for the stamping
    // body, the start and, with a change filter, the last start.
    private static Method.Builder tableMethod(SystemModel system, String name, boolean stamping) {
        var method = Method.newBuilder(name).addModifiers(Modifier.PRIVATE).addParameter(Names.TABLE, "table");
        if (takesDelta(system)) {
            method.addParameter(PrimitiveTypeName.FLOAT, "delta");
        }
        var values = system.values();
        for (int index = 0; index < values.size(); index++) {
            var value = values.get(index);
            var type = TypeNames.name(value.value().type());
            method.addParameter(
                    value.nullable() ? type.annotated(List.of(Annotation.of(Names.NULLABLE_TYPE))) : type,
                    "value" + index);
        }
        if (stamping) {
            method.addParameter(PrimitiveTypeName.INT, "start");
            if (system.aspect().filtered()) {
                method.addParameter(PrimitiveTypeName.INT, "since");
            }
        }
        return method;
    }

    private static CodeBlock tableArguments(SystemModel system, boolean stamping) {
        var arguments = new ArrayList<CodeBlock>();
        if (takesDelta(system)) {
            arguments.add(CodeBlock.of("delta"));
        }
        for (int index = 0; index < system.values().size(); index++) {
            arguments.add(CodeBlock.of("value$L", index));
        }
        if (stamping) {
            arguments.add(CodeBlock.of("start"));
            if (system.aspect().filtered()) {
                arguments.add(CodeBlock.of("since"));
            }
        }
        return arguments.isEmpty() ? CodeBlock.of("") : CodeBlock.of(", $L", CodeBlock.join(arguments, ", "));
    }

    // The plain body for one table: the loop of a system that only reads.
    static CodeBlock plain(SystemModel system, Map<TypeElement, Generated> components, Range range) {
        var body = range.start();
        attach(body, system);
        rows(body, system, components, range);
        return body.build();
    }

    // The stamping body for one table. Each tracked written component is compared after the call with what its row
    // held, through a snapshot for its accessor members, and a change is stamped with the start; an untracked one is
    // stored back as in the plain body. The latest stamp of each component written is raised once, in a finally, so
    // that the rows written before a throwing call are covered; accessor writes made before the throw persist, so a
    // catch compares and stamps the current row too.
    static CodeBlock stamped(SystemModel system, Map<TypeElement, Generated> components, Range range) {
        var body = range.start();
        attach(body, system);
        var written = system.written();
        for (var parameter : written) {
            var index = index(system, parameter);
            body.addStatement("int[] changed$L = table.changedStamps(id$L)", index, index);
        }
        var aspect = system.aspect();
        for (int index = 0; index < aspect.changed().size(); index++) {
            body.addStatement(
                    "int[] changedFilter$L = $T.requireNonNull(table.changedStamps($L))",
                    index,
                    Objects.class,
                    id(system, aspect.changed().get(index)));
        }
        for (int index = 0; index < aspect.added().size(); index++) {
            body.addStatement(
                    "int[] addedFilter$L = $T.requireNonNull(table.addedStamps($L))",
                    index,
                    Objects.class,
                    id(system, aspect.added().get(index)));
        }
        for (var parameter : written) {
            body.addStatement("boolean touched$L = false", index(system, parameter));
        }
        if (written.isEmpty()) {
            body.beginControlFlow("for (int row = $L; row < $L; row++)", range.from(), range.to());
            row(body, system, components);
            return body.endControlFlow().build();
        }
        body.addStatement("int row = $L", range.from())
                .beginControlFlow("try")
                .beginControlFlow("for (; row < $L; row++)", range.to());
        row(body, system, components);
        body.endControlFlow();
        var accessors = written.stream()
                .filter(parameter -> generated(components, parameter).hasAccessors())
                .toList();
        if (!accessors.isEmpty()) {
            body.nextControlFlow("catch ($T failure)", Throwable.class);
            for (var parameter : accessors) {
                var index = index(system, parameter);
                body.beginControlFlow("if (changed$L != null && c$L.$$accessorsChanged())", index, index)
                        .addStatement("changed$L[row] = start", index)
                        .addStatement("touched$L = true", index)
                        .endControlFlow();
            }
            body.addStatement("throw failure");
        }
        body.nextControlFlow("finally");
        for (var parameter : written) {
            var index = index(system, parameter);
            body.beginControlFlow("if (touched$L)", index)
                    .addStatement("table.raiseLatestStamp(id$L, start)", index)
                    .endControlFlow();
        }
        return body.endControlFlow().build();
    }

    // One row of the stamping body: the row's stamps tested against the window, the components placed, the accessor
    // members of the tracked written components saved, the call, then each written component stored back or compared
    // and stamped.
    private static void row(CodeBlock.Builder body, SystemModel system, Map<TypeElement, Generated> components) {
        var aspect = system.aspect();
        filter(body, aspect.changed().size(), "changedFilter");
        filter(body, aspect.added().size(), "addedFilter");
        var parameters = system.components();
        place(body, system, components);
        for (var parameter : system.written()) {
            if (generated(components, parameter).hasAccessors()) {
                var index = index(system, parameter);
                optional(
                        body,
                        parameter,
                        index,
                        CodeBlock.newBuilder()
                                .beginControlFlow("if (changed$L != null)", index)
                                .addStatement("c$L.$$snapshot()", index)
                                .endControlFlow()
                                .build());
            }
        }
        invoke(body, system);
        for (int index = 0; index < parameters.size(); index++) {
            var parameter = parameters.get(index);
            if (parameter.read()) {
                continue;
            }
            var write = CodeBlock.newBuilder();
            if (generated(components, parameter).hasFields()) {
                write.beginControlFlow("if (changed$L == null)", index)
                        .addStatement("c$L.$$store()", index)
                        .nextControlFlow("else if (c$L.$$storeChanged())", index);
            } else {
                write.beginControlFlow("if (changed$L != null && c$L.$$storeChanged())", index, index);
            }
            write.addStatement("changed$L[row] = start", index)
                    .addStatement("touched$L = true", index)
                    .endControlFlow();
            optional(body, parameter, index, write.build());
        }
    }

    // The test of one change filter on a row: whether one of its components' stamps lies in the window.
    private static void filter(CodeBlock.Builder body, int size, String prefix) {
        if (size == 0) {
            return;
        }
        var within = new ArrayList<CodeBlock>();
        for (int index = 0; index < size; index++) {
            within.add(CodeBlock.of("$T.within($L$L[row], since, start)", Names.STAMPS, prefix, index));
        }
        body.beginControlFlow("if (!($L))", CodeBlock.join(within, " || "))
                .addStatement("continue")
                .endControlFlow();
    }

    // Each component attached to the table's columns, a @Nullable one only where the table has it; and the entity
    // handles, if the method takes them.
    static void attach(CodeBlock.Builder loop, SystemModel system) {
        var parameters = system.components();
        for (int index = 0; index < parameters.size(); index++) {
            if (parameters.get(index).nullable()) {
                loop.addStatement("int f$L = table.column(id$L)", index, index)
                        .addStatement("boolean p$L = f$L >= 0", index, index)
                        .beginControlFlow("if (p$L)", index)
                        .addStatement("c$L.$$attach(table, f$L)", index, index)
                        .endControlFlow();
            } else {
                loop.addStatement("c$L.$$attach(table, table.column(id$L))", index, index);
            }
        }
        if (system.takesEntityId()) {
            loop.addStatement("$T entities = table.entities()", ArrayTypeName.of(PrimitiveTypeName.LONG));
        }
    }

    // The rows of the plain body: place, call, store back.
    static void rows(CodeBlock.Builder loop, SystemModel system, Map<TypeElement, Generated> components, Range range) {
        var parameters = system.components();
        loop.beginControlFlow("for (int row = $L; row < $L; row++)", range.from(), range.to());
        place(loop, system, components);
        invoke(loop, system);
        for (int index = 0; index < parameters.size(); index++) {
            var parameter = parameters.get(index);
            if (generated(components, parameter).hasFields() && !parameter.read()) {
                optional(loop, parameter, index, CodeBlock.of("c$L.$$store();\n", index));
            }
        }
        loop.endControlFlow();
    }

    // The components placed on the row, and the fields of those that have some loaded.
    private static void place(CodeBlock.Builder loop, SystemModel system, Map<TypeElement, Generated> components) {
        var parameters = system.components();
        for (int index = 0; index < parameters.size(); index++) {
            optional(loop, parameters.get(index), index, CodeBlock.of("c$L.$$row(row);\n", index));
        }
        for (int index = 0; index < parameters.size(); index++) {
            if (generated(components, parameters.get(index)).hasFields()) {
                optional(loop, parameters.get(index), index, CodeBlock.of("c$L.$$load();\n", index));
            }
        }
    }

    // The call, then each query reset.
    private static void invoke(CodeBlock.Builder loop, SystemModel system) {
        loop.addStatement("host.$L($L)", system.method().getSimpleName().toString(), arguments(system));
        for (int index = 0; index < system.queries().size(); index++) {
            loop.addStatement("$T.reset(q$L)", Names.QUERIES, index);
        }
    }

    /// Adds statements on a component, guarded by its presence local when the parameter is `@Nullable`.
    static void optional(CodeBlock.Builder loop, ComponentParameter parameter, int index, CodeBlock statements) {
        if (parameter.nullable()) {
            loop.beginControlFlow("if (p$L)", index).add(statements).endControlFlow();
        } else {
            loop.add(statements);
        }
    }

    /// Returns the index of a component parameter among the component parameters, which names its fields and locals.
    static int index(MemberModel system, ComponentParameter parameter) {
        return system.components().indexOf(parameter);
    }

    /// Returns the id field of a component a change filter names: its parameter's, or one numbered after the
    /// parameters'.
    static String id(MemberModel system, TypeElement component) {
        var parameters = system.components();
        for (int index = 0; index < parameters.size(); index++) {
            if (parameters.get(index).component().equals(component)) {
                return "id" + index;
            }
        }
        return "id" + (parameters.size() + system.filterOnly().indexOf(component));
    }

    /// Returns what was generated for a component parameter's component.
    static Generated generated(Map<TypeElement, Generated> components, ComponentParameter parameter) {
        return Objects.requireNonNull(components.get(parameter.component()));
    }

    /// Returns the name of the store class of a store parameter's component, `$C$$Store`.
    static ClassName storeName(StoreParameter parameter) {
        return ClassName.of(parameter.component()).generatedName("Store");
    }

    private static CodeBlock arguments(SystemModel system) {
        return arguments(system, CodeBlock.of("entities[row]"));
    }

    /// Returns the arguments of a member's call, the entity handle given as an expression.
    static CodeBlock arguments(MemberModel system, CodeBlock entity) {
        var arguments = new ArrayList<CodeBlock>();
        int component = 0;
        int store = 0;
        int query = 0;
        int value = 0;
        for (var parameter : system.parameters()) {
            arguments.add(
                    switch (parameter) {
                        case ComponentParameter optional
                        when optional.nullable() -> {
                            var index = component++;
                            yield CodeBlock.of("p$L ? c$L : null", index, index);
                        }
                        case ComponentParameter _ -> CodeBlock.of("c$L", component++);
                        case DeltaParameter _ -> CodeBlock.of("delta");
                        case EntityIdParameter _ -> entity;
                        case WorldParameter _ -> CodeBlock.of("world");
                        case CommandsParameter _ -> CodeBlock.of("commands");
                        case StoreParameter _ -> CodeBlock.of("s$L", store++);
                        case QueryParameter _ -> CodeBlock.of("q$L", query++);
                        case ValueParameter _ -> CodeBlock.of("value$L", value++);
                    });
        }
        return CodeBlock.join(arguments, ", ");
    }

    /// The rows a per-table body runs over: a whole table, its size in a local `n`, or a chunk's range.
    ///
    /// @param from the first row, an expression
    /// @param to the bound, exclusive, an expression
    /// @param sized whether the body starts by reading the table's size into `n`
    record Range(String from, String to, boolean sized) {

        /// Every row of the table.
        static final Range TABLE = new Range("0", "n", true);

        /// The rows of a chunk, `[fromRow, toRow)`.
        static final Range CHUNK = new Range("fromRow", "toRow", false);

        /// Returns a body builder, which reads the table's size first for a whole table.
        CodeBlock.Builder start() {
            var body = CodeBlock.newBuilder();
            return sized ? body.addStatement("int n = table.size()") : body;
        }
    }
}
