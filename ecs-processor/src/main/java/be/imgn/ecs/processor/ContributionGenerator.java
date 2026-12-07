package be.imgn.ecs.processor;

import be.imgn.gaia.processing.source.Annotation;
import be.imgn.gaia.processing.source.ArrayTypeName;
import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.CodeBlock;
import be.imgn.gaia.processing.source.Field;
import be.imgn.gaia.processing.source.JavaFile;
import be.imgn.gaia.processing.source.Method;
import be.imgn.gaia.processing.source.ParameterizedTypeName;
import be.imgn.gaia.processing.source.Type;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;

/// Generates `$Host$$Systems`, the contribution inject adds to the runtime's set: it creates the host's systems
/// with the engine's component ids, sharing one host instance. A system taking `Commands` or a store gets its
/// buffer from the engine, and one store per store parameter, owned by that buffer; a system taking `Query`
/// parameters gets one query per parameter, built by the engine from the parameter's aspect. A contribution whose
/// systems provide or consume values lists those uses, as constants the engine checks before calling `create`, and
/// casts each value's slot once, to its descriptor's final class.
///
/// A host with observers gets them from the contribution's `observers`, which the engine calls after `create`: both
/// share one host instance, taken from the provider by the first of them, and each observer gets its buffer, stores,
/// queries and value slots as a system does. Members are numbered in declaration order, systems and observers alike.
final class ContributionGenerator {

    private ContributionGenerator() {}

    /// Returns the source of the contribution of a host.
    ///
    /// @param elements the element utilities, for binary names
    /// @param host the host class
    /// @param members its systems and observers, in declaration order
    static JavaFile generate(Elements elements, TypeElement host, List<MemberModel> members) {
        var systems = members.stream()
                .filter(SystemModel.class::isInstance)
                .map(SystemModel.class::cast)
                .toList();
        var observers = members.stream()
                .filter(ObserverModel.class::isInstance)
                .map(ObserverModel.class::cast)
                .toList();
        var hostType = ClassName.of(host);
        var name = hostType.generatedName("Systems");
        var provider = ParameterizedTypeName.of(Names.PROVIDER, hostType);
        var type = Type.newClassBuilder(name)
                .addAnnotation(Annotation.newBuilder(Names.INTO_SET)
                        .addMember("value", "$T.class", Names.SYSTEM_CONTRIBUTION)
                        .build())
                .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .superclass(Names.SYSTEM_CONTRIBUTION)
                .addField(provider, "provider", Modifier.PRIVATE, Modifier.FINAL)
                .addMethod(Method.newConstructorBuilder()
                        .addAnnotation(Names.INJECT)
                        .addModifiers(Modifier.PUBLIC)
                        .addParameter(provider, "provider")
                        .addStatement("this.provider = provider")
                        .build())
                .addMethod(create(elements, host, members, systems, !observers.isEmpty()));
        if (!observers.isEmpty()) {
            type.addField(Field.newBuilder(hostType, "instance", Modifier.PRIVATE)
                            .addAnnotation(Names.NULLABLE_TYPE)
                            .build())
                    .addMethod(Method.newBuilder("host")
                            .addModifiers(Modifier.PRIVATE)
                            .returns(hostType)
                            .addStatement("var host = instance")
                            .beginControlFlow("if (host == null)")
                            .addStatement("host = provider.get()")
                            .addStatement("instance = host")
                            .endControlFlow()
                            .addStatement("return host")
                            .build())
                    .addMethod(observers(elements, host, members, observers));
        }
        if (members.stream().anyMatch(ContributionGenerator::usesValues)) {
            type.addMethod(values(elements, host, members));
        }
        return JavaFile.newBuilder(name.packageName(), type.build()).build();
    }

    // Whether a member provides or consumes a value.
    private static boolean usesValues(MemberModel member) {
        return !member.values().isEmpty() || member.provision() != null;
    }

    // The values the members provide and consume, each provision then each consumed parameter, in declaration order:
    // constants, which engine build reads before it calls create.
    private static Method values(Elements elements, TypeElement host, List<MemberModel> members) {
        var uses = new ArrayList<CodeBlock>();
        for (var member : members) {
            var method = member.method().getSimpleName().toString();
            var provision = member.provision();
            if (provision != null) {
                uses.add(use(elements, host, method, provision.value(), true, provision.nullable()));
            }
            for (var parameter : member.values()) {
                uses.add(use(elements, host, method, parameter.value(), false, parameter.nullable()));
            }
        }
        return Method.newBuilder("values")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.of(ClassName.of(List.class), Names.VALUE_USE))
                .addCode(CodeBlock.newBuilder()
                        .add("return $T.of(\n", List.class)
                        .indent()
                        .add(CodeBlock.join(uses, ",\n"))
                        .unindent()
                        .add(");\n")
                        .build())
                .build();
    }

    private static CodeBlock use(
            Elements elements, TypeElement host, String method, ValueModel value, boolean provides, boolean nullable) {
        return CodeBlock.of(
                "new $T($S, $S, $S, $T.$L, $S, $L, $L)",
                Names.VALUE_USE,
                binaryName(elements, host),
                method,
                value.binaryName(elements),
                Names.COLUMN_KIND,
                value.kind().name(),
                value.typeName(elements),
                provides,
                nullable);
    }

    private static Method create(
            Elements elements,
            TypeElement host,
            List<MemberModel> members,
            List<SystemModel> systems,
            boolean observers) {
        var create = Method.newBuilder("create")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ArrayTypeName.of(Names.GENERATED_SYSTEM))
                .addParameter(Names.ENGINE_CONTEXT, "context");
        if (systems.isEmpty()) {
            return create.addStatement("return new $T[0]", Names.GENERATED_SYSTEM)
                    .build();
        }
        create.addStatement(observers ? "var host = host()" : "var host = provider.get()");
        if (systems.stream().anyMatch(SystemModel::takesWorld)) {
            create.addStatement("var world = context.world()");
        }
        // A store's component id is looked up per store, so that a missing descriptor names the system.
        var ids = new LinkedHashMap<String, String>();
        for (var system : systems) {
            var named = new ArrayList<TypeElement>();
            system.components().forEach(parameter -> named.add(parameter.component()));
            named.addAll(system.filterOnly());
            for (var component : named) {
                var binaryName = binaryName(elements, component);
                if (!ids.containsKey(binaryName)) {
                    var id = "id" + ids.size();
                    ids.put(binaryName, id);
                    create.addStatement("int $L = context.componentId($S)", id, binaryName);
                }
            }
        }
        var slots = slots(elements, systems, create);
        // The engine creates a buffer per system on its first call with the system's info; queries name it too. Locals
        // are numbered by declaration index.
        for (var system : systems) {
            var index = members.indexOf(system);
            if (namesInfo(system)) {
                create.addStatement("var info$L = $L", index, info(elements, host, system, index));
            }
            if (system.buffered()) {
                create.addStatement("var commands$L = context.commands(info$L)", index, index);
            }
        }
        var created = CodeBlock.newBuilder()
                .add("return new $T[] {\n", Names.GENERATED_SYSTEM)
                .indent();
        for (var system : systems) {
            created.add("$L,\n", newSystem(elements, host, system, members.indexOf(system), ids, slots));
        }
        return create.addCode(created.unindent().add("};\n").build()).build();
    }

    // A value's slot is cast once per contribution, to its descriptor's final class, which knows its exact type: engine
    // build has compared the value's kind and type with the descriptor's before calling create. Returns the local of
    // each value, by binary name.
    private static Map<String, String> slots(
            Elements elements, List<? extends MemberModel> members, Method.Builder create) {
        var slots = new LinkedHashMap<String, String>();
        for (var member : members) {
            var used = new ArrayList<ValueModel>();
            member.values().forEach(parameter -> used.add(parameter.value()));
            var provision = member.provision();
            if (provision != null) {
                used.add(provision.value());
            }
            for (var value : used) {
                var binaryName = value.binaryName(elements);
                if (!slots.containsKey(binaryName)) {
                    var slot = "value" + slots.size();
                    slots.put(binaryName, slot);
                    create.addStatement(
                            "var $L = (($T) context.value($S)).slot()", slot, value.descriptor(), binaryName);
                }
            }
        }
        return slots;
    }

    // A system names its info in a local when its buffer or its queries are created with it.
    private static boolean namesInfo(SystemModel system) {
        return system.buffered() || !system.queries().isEmpty();
    }

    // The constructor, then a copy for each of the aspect, the change filters, the phase, the interval and the
    // constraints that differ from the defaults: the component parameters, no filter, the group's main phase, no
    // interval and no constraint; then, always, the access. A standalone system has a null group and no flush flag,
    // phase or constraint.
    private static CodeBlock info(Elements elements, TypeElement host, SystemModel system, int index) {
        var info = new ArrayList<CodeBlock>();
        info.add(CodeBlock.of("$S", binaryName(elements, host)));
        info.add(CodeBlock.of("$S", system.method().getSimpleName().toString()));
        info.add(CodeBlock.of("$L", index));
        var group = system.group();
        var phase = system.phase();
        if (group == null) {
            info.add(CodeBlock.of("null"));
        } else {
            info.add(CodeBlock.of("$S", binaryName(elements, group)));
            info.add(CodeBlock.of("$L", system.flush()));
        }
        for (var parameter : system.components()) {
            info.add(CodeBlock.of("$S", binaryName(elements, parameter.component())));
        }
        var created = CodeBlock.of("new $T($L)", Names.SYSTEM_INFO, CodeBlock.join(info, ", "));
        if (!system.plainAspect()) {
            var aspect = system.aspect();
            created = CodeBlock.of(
                    "$L.withAspect($L, $L, $L)",
                    created,
                    names(elements, aspect.all()),
                    names(elements, aspect.none()),
                    names(elements, aspect.any()));
        }
        if (system.aspect().filtered()) {
            created = CodeBlock.of(
                    "$L.withChanges($L, $L)",
                    created,
                    names(elements, system.aspect().changed()),
                    names(elements, system.aspect().added()));
        }
        if (phase != null && !phase.equals(group)) {
            created = CodeBlock.of("$L.withPhase($S)", created, binaryName(elements, phase));
        }
        if (system.interval() > 0) {
            created = CodeBlock.of("$L.withInterval($L)", created, SystemGenerator.floatLiteral(system.interval()));
        }
        if (!system.constraints().isEmpty()) {
            var constraints = system.constraints().stream()
                    .map(constraint -> CodeBlock.of(
                            "new $T($L, $S, $S)",
                            Names.ORDERING_CONSTRAINT,
                            constraint.before(),
                            binaryName(elements, constraint.host()),
                            constraint.method()))
                    .toList();
            created = CodeBlock.of("$L.withConstraints($L)", created, CodeBlock.join(constraints, ", "));
        }
        return CodeBlock.of("$L.withAccess($L)", created, access(elements, system.access()));
    }

    // What the system reads and writes, its keys by binary name.
    private static CodeBlock access(Elements elements, AccessModel access) {
        return CodeBlock.of(
                "new $T($L, $L, $L, $L, $L)",
                Names.SYSTEM_ACCESS,
                keys(elements, access.reads()),
                keys(elements, access.writes()),
                access.declared(),
                access.groupParallel(),
                access.parallel());
    }

    // A List<String> of binary names.
    private static CodeBlock keys(Elements elements, List<TypeElement> types) {
        var names = types.stream()
                .map(type -> CodeBlock.of("$S", binaryName(elements, type)))
                .toList();
        return CodeBlock.of("$T.of($L)", List.class, CodeBlock.join(names, ", "));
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

    private static CodeBlock newSystem(
            Elements elements,
            TypeElement host,
            SystemModel system,
            int index,
            Map<String, String> ids,
            Map<String, String> slots) {
        var arguments = new ArrayList<CodeBlock>();
        arguments.add(namesInfo(system) ? CodeBlock.of("info$L", index) : info(elements, host, system, index));
        arguments.add(CodeBlock.of("host"));
        if (system.takesWorld()) {
            arguments.add(CodeBlock.of("world"));
        }
        for (var parameter : system.components()) {
            arguments.add(CodeBlock.of("$L", ids.get(binaryName(elements, parameter.component()))));
        }
        for (var component : system.filterOnly()) {
            arguments.add(CodeBlock.of("$L", ids.get(binaryName(elements, component))));
        }
        inputs(elements, system, index, slots, arguments);
        var provision = system.provision();
        if (provision != null) {
            arguments.add(CodeBlock.of("$L", slots.get(provision.value().binaryName(elements))));
        }
        return CodeBlock.of("new $T($L)", SystemGenerator.name(system), CodeBlock.join(arguments, ", "));
    }

    // The observers, in declaration order, with the host instance of the systems: the component ids, the value slots,
    // then per observer its info, its buffer, and the observer with its stores and queries.
    private static Method observers(
            Elements elements, TypeElement host, List<MemberModel> members, List<ObserverModel> observers) {
        var method = Method.newBuilder("observers")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ArrayTypeName.of(Names.GENERATED_OBSERVER))
                .addParameter(Names.ENGINE_CONTEXT, "context")
                .addStatement("var host = host()");
        if (observers.stream().anyMatch(ObserverModel::takesWorld)) {
            method.addStatement("var world = context.world()");
        }
        var ids = new LinkedHashMap<String, String>();
        for (var observer : observers) {
            for (var component : ObserverGenerator.idComponents(observer)) {
                var binaryName = binaryName(elements, component);
                if (!ids.containsKey(binaryName)) {
                    var id = "id" + ids.size();
                    ids.put(binaryName, id);
                    method.addStatement("int $L = context.componentId($S)", id, binaryName);
                }
            }
        }
        var slots = slots(elements, observers, method);
        for (var observer : observers) {
            var index = members.indexOf(observer);
            method.addStatement("var info$L = $L", index, observerInfo(elements, host, observer, index));
            if (observer.buffered()) {
                method.addStatement("var commands$L = context.commands(info$L)", index, index);
            }
        }
        var created = CodeBlock.newBuilder()
                .add("return new $T[] {\n", Names.GENERATED_OBSERVER)
                .indent();
        for (var observer : observers) {
            created.add("$L,\n", newObserver(elements, observer, members.indexOf(observer), ids, slots));
        }
        return method.addCode(created.unindent().add("};\n").build()).build();
    }

    // The constructor, then a copy for each of the aspect, the change filters and the captured components that differ
    // from the defaults: the observed component and every component parameter, no filter, nothing captured.
    private static CodeBlock observerInfo(Elements elements, TypeElement host, ObserverModel observer, int index) {
        var info = new ArrayList<CodeBlock>();
        info.add(CodeBlock.of("$S", binaryName(elements, host)));
        info.add(CodeBlock.of("$S", observer.method().getSimpleName().toString()));
        info.add(CodeBlock.of("$L", index));
        info.add(CodeBlock.of("$T.$L", Names.OBSERVER_EVENT, observer.event().name()));
        var observed = observer.observed();
        info.add(observed == null ? CodeBlock.of("null") : CodeBlock.of("$S", binaryName(elements, observed)));
        for (var parameter : observer.components()) {
            info.add(CodeBlock.of("$S", binaryName(elements, parameter.component())));
        }
        var created = CodeBlock.of("new $T($L)", Names.OBSERVER_INFO, CodeBlock.join(info, ", "));
        var aspect = observer.aspect();
        if (!observer.plainAspect()) {
            created = CodeBlock.of(
                    "$L.withAspect($L, $L, $L)",
                    created,
                    names(elements, aspect.all()),
                    names(elements, aspect.none()),
                    names(elements, aspect.any()));
        }
        if (aspect.filtered()) {
            created = CodeBlock.of(
                    "$L.withChanges($L, $L)",
                    created,
                    names(elements, aspect.changed()),
                    names(elements, aspect.added()));
        }
        if (!observer.captured().isEmpty()) {
            created = CodeBlock.of("$L.withCaptured($L)", created, names(elements, observer.captured()));
        }
        return created;
    }

    private static CodeBlock newObserver(
            Elements elements, ObserverModel observer, int index, Map<String, String> ids, Map<String, String> slots) {
        var arguments = new ArrayList<CodeBlock>();
        arguments.add(CodeBlock.of("info$L", index));
        arguments.add(CodeBlock.of("host"));
        if (observer.takesWorld()) {
            arguments.add(CodeBlock.of("world"));
        }
        for (var component : ObserverGenerator.idComponents(observer)) {
            arguments.add(CodeBlock.of("$L", ids.get(binaryName(elements, component))));
        }
        inputs(elements, observer, index, slots, arguments);
        return CodeBlock.of("new $T($L)", ObserverGenerator.name(observer), CodeBlock.join(arguments, ", "));
    }

    // The arguments of a member's Commands, stores, queries and consumed values, after its ids.
    private static void inputs(
            Elements elements, MemberModel member, int index, Map<String, String> slots, List<CodeBlock> arguments) {
        if (member.takesCommands()) {
            arguments.add(CodeBlock.of("commands$L", index));
        }
        for (var parameter : member.stores()) {
            arguments.add(CodeBlock.of(
                    "new $T(context.stores(), context.storeComponentId(info$L, $S), $L, commands$L)",
                    SystemGenerator.storeName(parameter),
                    index,
                    binaryName(elements, parameter.component()),
                    parameter.read(),
                    index));
        }
        for (var parameter : member.queries()) {
            var aspect = parameter.aspect();
            var arrays = new ArrayList<CodeBlock>(List.of(
                    names(elements, aspect.all()), names(elements, aspect.none()), names(elements, aspect.any())));
            if (aspect.filtered()) {
                arrays.add(names(elements, aspect.changed()));
                arrays.add(names(elements, aspect.added()));
            }
            arguments.add(CodeBlock.of("context.query(info$L, $L)", index, CodeBlock.join(arrays, ", ")));
        }
        for (var parameter : member.values()) {
            arguments.add(CodeBlock.of("$L", slots.get(parameter.value().binaryName(elements))));
        }
    }

    private static String binaryName(Elements elements, TypeElement type) {
        return elements.getBinaryName(type).toString();
    }
}
