package be.imgn.ecs.processor;

import be.imgn.ecs.processor.Components.Generated;
import be.imgn.ecs.processor.SystemGenerator.Range;
import be.imgn.gaia.processing.source.Annotation;
import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.CodeBlock;
import be.imgn.gaia.processing.source.Method;
import be.imgn.gaia.processing.source.PrimitiveTypeName;
import be.imgn.gaia.processing.source.Type;
import be.imgn.gaia.processing.source.TypeName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;

/// Adds to a `@Parallel` system's class the four entry points the engine calls when it splits the system's rows into
/// chunks run on its workers; the `run(float)` of the path without workers stays as it is.
///
/// - `openNode`, on the primary instance, once per tick: the interval check, the start and last start, the value reads
///   with their null checks and the queries begun, all kept in node fields.
/// - `prepareChunks`, on each worker instance: the primary's node fields copied, then its own queries begun.
/// - The chunk `run`, on any participant: the per-table body of the path without workers over a row range, reading
///   the node fields, with the chunk's buffer wherever the method takes `Commands`.
/// - `newWorkerInstance`: another instance with this one's component ids and value slots, and the stores, queries
///   and buffer of the worker's context.
///
/// The engine ends every begun instance's queries itself.
final class ParallelGenerator {

    private ParallelGenerator() {}

    /// Adds the node fields and the four entry points of a `@Parallel` system.
    ///
    /// @param elements the element utilities, for binary names
    /// @param type the system class
    /// @param system the system method
    /// @param components what was generated for each component the system takes
    static void add(Elements elements, Type.Builder type, SystemModel system, Map<TypeElement, Generated> components) {
        for (var field : fields(system)) {
            type.addField(field.type(), field.name(), Modifier.PRIVATE);
        }
        var name = SystemGenerator.name(system);
        type.addMethod(openNode(system))
                .addMethod(prepareChunks(system, name))
                .addMethod(chunk(system, components))
                .addMethod(newWorkerInstance(elements, system, name));
    }

    private static List<NodeField> fields(SystemModel system) {
        var fields = new ArrayList<NodeField>();
        if (SystemGenerator.takesDelta(system)) {
            fields.add(new NodeField(PrimitiveTypeName.FLOAT, "nodeDelta"));
        }
        if (system.begins()) {
            fields.add(new NodeField(PrimitiveTypeName.INT, "nodeStart"));
        }
        if (system.windowed()) {
            fields.add(new NodeField(PrimitiveTypeName.INT, "nodeSince"));
        }
        var values = system.values();
        for (int index = 0; index < values.size(); index++) {
            var type = values.get(index).value().type();
            var name = TypeNames.name(type);
            // A reference value's field holds nothing until the first openNode.
            fields.add(new NodeField(
                    type.getKind().isPrimitive() ? name : name.annotated(List.of(Annotation.of(Names.NULLABLE_TYPE))),
                    "nodeValue" + index));
        }
        return fields;
    }

    // The interval check on the primary's accumulator, then the start, the last start and the values kept, and the
    // queries begun.
    private static Method openNode(SystemModel system) {
        boolean interval = system.interval() > 0;
        var open = Method.newBuilder("openNode")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(PrimitiveTypeName.BOOLEAN)
                .addParameter(PrimitiveTypeName.FLOAT, interval ? "tickDelta" : "delta");
        if (interval) {
            SystemGenerator.prelude(open, system, "return false");
        }
        if (SystemGenerator.takesDelta(system)) {
            open.addStatement("nodeDelta = delta");
        }
        if (system.begins()) {
            open.addStatement("nodeStart = begin()");
        }
        if (system.windowed()) {
            open.addStatement("nodeSince = since()");
        }
        SystemGenerator.read(open, system);
        for (int index = 0; index < system.values().size(); index++) {
            open.addStatement("nodeValue$L = value$L", index, index);
        }
        beginQueries(open, system);
        return open.addStatement("return true").build();
    }

    // The primary's node fields copied, then this instance's queries begun.
    private static Method prepareChunks(SystemModel system, ClassName name) {
        var prepare = Method.newBuilder("prepareChunks")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(Names.GENERATED_SYSTEM, "primary");
        var fields = fields(system);
        if (!fields.isEmpty()) {
            prepare.addStatement("var node = ($T) primary", name);
            for (var field : fields) {
                prepare.addStatement("$L = node.$L", field.name(), field.name());
            }
        }
        beginQueries(prepare, system);
        return prepare.build();
    }

    // The values kept by openNode, into the locals the per-table bodies pass; a non-null one was checked there.
    private static void readValues(Method.Builder run, SystemModel system) {
        var values = system.values();
        for (int index = 0; index < values.size(); index++) {
            var parameter = values.get(index);
            if (parameter.nullable() || parameter.value().type().getKind().isPrimitive()) {
                run.addStatement("var value$L = nodeValue$L", index, index);
            } else {
                run.addStatement("var value$L = $T.requireNonNull(nodeValue$L)", index, Objects.class, index);
            }
        }
    }

    // Each query begun, a change-filtered one with the node's window.
    private static void beginQueries(Method.Builder method, SystemModel system) {
        var queries = system.queries();
        for (int index = 0; index < queries.size(); index++) {
            if (queries.get(index).aspect().filtered()) {
                method.addStatement("$T.begin(q$L, nodeSince, nodeStart)", Names.QUERIES, index);
            } else {
                method.addStatement("$T.begin(q$L)", Names.QUERIES, index);
            }
        }
    }

    // One chunk: the node fields read into the locals the per-table bodies use, then the body of the path without
    // workers over the chunk's rows. The buffer parameter is named as the field the calls pass, so that they pass the
    // chunk's buffer.
    private static Method chunk(SystemModel system, Map<TypeElement, Generated> components) {
        var run = Method.newBuilder("run")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(Names.TABLE, "table")
                .addParameter(PrimitiveTypeName.INT, "fromRow")
                .addParameter(PrimitiveTypeName.INT, "toRow")
                .addParameter(Names.COMMANDS_TYPE, "commands");
        if (SystemGenerator.takesDelta(system)) {
            run.addStatement("float delta = nodeDelta");
        }
        if (system.begins()) {
            run.addStatement("int start = nodeStart");
        }
        if (system.windowed()) {
            run.addStatement("int since = nodeSince");
        }
        readValues(run, system);
        if (!SystemGenerator.stamping(system)) {
            var body = Range.CHUNK.start();
            SystemGenerator.attach(body, system);
            SystemGenerator.rows(body, system, components, Range.CHUNK);
            return run.addCode(body.build()).build();
        }
        var aspect = system.aspect();
        if (aspect.filtered()) {
            for (var filter : List.of(aspect.changed(), aspect.added())) {
                if (filter.isEmpty()) {
                    continue;
                }
                var newer = filter.stream()
                        .map(component -> CodeBlock.of(
                                "$T.newer(table.latestStamp($L), since)",
                                Names.STAMPS,
                                SystemGenerator.id(system, component)))
                        .toList();
                run.beginControlFlow("if (!($L))", CodeBlock.join(newer, " || "))
                        .addStatement("return")
                        .endControlFlow();
            }
            return run.addCode(SystemGenerator.stamped(system, components, Range.CHUNK))
                    .build();
        }
        var untracked = system.written().stream()
                .map(parameter ->
                        CodeBlock.of("table.changedStamps(id$L) == null", SystemGenerator.index(system, parameter)))
                .toList();
        return run.beginControlFlow("if ($L)", CodeBlock.join(untracked, " && "))
                .addCode(SystemGenerator.plain(system, components, Range.CHUNK))
                .nextControlFlow("else")
                .addCode(SystemGenerator.stamped(system, components, Range.CHUNK))
                .endControlFlow()
                .build();
    }

    // Another instance with this one's component ids and value slots; its buffer, stores and queries come from the
    // worker's context, the queries with the aspects of the contribution's.
    private static Method newWorkerInstance(Elements elements, SystemModel system, ClassName name) {
        var method = Method.newBuilder("newWorkerInstance")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(Names.GENERATED_SYSTEM)
                .addParameter(Names.ENGINE_CONTEXT, "context");
        if (system.buffered()) {
            method.addStatement("var commands = context.commands(info())");
        }
        var arguments = new ArrayList<CodeBlock>();
        arguments.add(CodeBlock.of("info()"));
        arguments.add(CodeBlock.of("host"));
        if (system.takesWorld()) {
            arguments.add(CodeBlock.of("world"));
        }
        var ids = system.components().size() + system.filterOnly().size();
        for (int index = 0; index < ids; index++) {
            arguments.add(CodeBlock.of("id$L", index));
        }
        if (system.takesCommands()) {
            arguments.add(CodeBlock.of("commands"));
        }
        for (var store : system.stores()) {
            arguments.add(CodeBlock.of(
                    "new $T(context.stores(), context.storeComponentId(info(), $S), $L, commands)",
                    SystemGenerator.storeName(store),
                    binaryName(elements, store.component()),
                    store.read()));
        }
        for (var query : system.queries()) {
            var aspect = query.aspect();
            var arrays = new ArrayList<CodeBlock>(List.of(
                    names(elements, aspect.all()), names(elements, aspect.none()), names(elements, aspect.any())));
            if (aspect.filtered()) {
                arrays.add(names(elements, aspect.changed()));
                arrays.add(names(elements, aspect.added()));
            }
            arguments.add(CodeBlock.of("context.query(info(), $L)", CodeBlock.join(arrays, ", ")));
        }
        for (int index = 0; index < system.values().size(); index++) {
            arguments.add(CodeBlock.of("v$L", index));
        }
        return method.addStatement("return new $T($L)", name, CodeBlock.join(arguments, ", "))
                .build();
    }

    // A String[] of binary names.
    private static CodeBlock names(Elements elements, List<TypeElement> types) {
        var names = types.stream()
                .map(type -> CodeBlock.of("$S", binaryName(elements, type)))
                .toList();
        return names.isEmpty()
                ? CodeBlock.of("new $T[] {}", String.class)
                : CodeBlock.of("new $T[] {$L}", String.class, CodeBlock.join(names, ", "));
    }

    private static String binaryName(Elements elements, TypeElement type) {
        return elements.getBinaryName(type).toString();
    }

    // A field the primary instance sets in openNode, and each worker instance copies in prepareChunks.
    private record NodeField(TypeName type, String name) {}
}
