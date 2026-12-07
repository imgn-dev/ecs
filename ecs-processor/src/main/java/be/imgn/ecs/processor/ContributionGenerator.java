package be.imgn.ecs.processor;

import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.source.Annotation;
import be.imgn.gaia.processing.source.ArrayTypeName;
import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.CodeBlock;
import be.imgn.gaia.processing.source.JavaFile;
import be.imgn.gaia.processing.source.Method;
import be.imgn.gaia.processing.source.ParameterizedTypeName;
import be.imgn.gaia.processing.source.Type;
import be.imgn.gaia.processing.source.WildcardTypeName;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;

/// Generates `$Host$$Systems`, the contribution inject adds to the runtime's set.
///
/// Engine build reads its constants before it creates anything: the host class, the metadata of every member, the
/// layout hash of each component a member was compiled against, and the values the members provide and consume. It
/// then decides which members it builds, and `create` and `observers` instantiate only those, each inside its
/// `context.builds(...)` guard: a filtered member looks up no component id, buffer, store, query or value slot. The
/// host instance comes from the provider at most once, when the first built member needs it, and systems and
/// observers share it; a host whose members are all filtered out is never created. A value's slot is resolved once
/// per contribution, by the first built member that uses it, and cast to its descriptor's final class.
///
/// The contribution carries the host's conditioning annotations, so that inject leaves it out with its host.
/// Members are numbered in declaration order, systems and observers alike.
final class ContributionGenerator {

    private ContributionGenerator() {}

    /// Returns the source of the contribution of a host.
    ///
    /// @param context the processing context
    /// @param host the host class
    /// @param members its systems and observers, in declaration order
    /// @param hashes the layout hash of every component the members use
    static JavaFile generate(
            ProcessingContext context, TypeElement host, List<MemberModel> members, Map<TypeElement, Long> hashes) {
        var elements = context.elements();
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
                        .build());
        for (var condition : context.annotationsAnnotatedWith(host, Names.CONDITIONING_ANNOTATION)) {
            type.addAnnotation(Annotation.of(condition.mirror()));
        }
        type.addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .superclass(Names.SYSTEM_CONTRIBUTION)
                .addField(provider, "provider", Modifier.PRIVATE, Modifier.FINAL);
        var memberList = ParameterizedTypeName.of(ClassName.of(List.class), Names.MEMBER_INFO);
        type.addField(memberList, "members", Modifier.PRIVATE, Modifier.FINAL)
                .addMethod(constructor(elements, host, members, provider, type));
        type.addField(hostType.annotated(Annotation.of(Names.NULLABLE_TYPE)), "instance", Modifier.PRIVATE)
                .addMethod(Method.newBuilder("hostType")
                        .addAnnotation(Override.class)
                        .addModifiers(Modifier.PUBLIC)
                        .returns(ParameterizedTypeName.of(ClassName.of(Class.class), WildcardTypeName.unbounded()))
                        .addStatement("return $T.class", hostType)
                        .build())
                .addMethod(Method.newBuilder("members")
                        .addAnnotation(Override.class)
                        .addModifiers(Modifier.PUBLIC)
                        .returns(memberList)
                        .addStatement("return members")
                        .build())
                .addMethod(layouts(elements, members, hashes))
                .addMethod(host(hostType));
        var slots = slots(elements, members, type);
        type.addMethod(create(elements, members, systems, slots));
        if (!observers.isEmpty()) {
            type.addMethod(observers(elements, members, observers, slots));
        }
        if (members.stream().anyMatch(ContributionGenerator::usesValues)) {
            type.addMethod(values(elements, host, members));
        }
        return JavaFile.newBuilder(name.packageName(), type.build()).build();
    }

    // The host instance, taken from the provider by the first built member that needs it.
    private static Method host(ClassName hostType) {
        return Method.newBuilder("host")
                .addModifiers(Modifier.PRIVATE)
                .returns(hostType)
                .addStatement("var host = instance")
                .beginControlFlow("if (host == null)")
                .addStatement("host = provider.get()")
                .addStatement("instance = host")
                .endControlFlow()
                .addStatement("return host")
                .build();
    }

    // The constructor: the provider, then the info of every member, each in a field, and the list of them.
    private static Method constructor(
            Elements elements,
            TypeElement host,
            List<MemberModel> members,
            ParameterizedTypeName provider,
            Type.Builder type) {
        var constructor = Method.newConstructorBuilder()
                .addAnnotation(Names.INJECT)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(provider, "provider")
                .addStatement("this.provider = provider");
        var infos = new ArrayList<CodeBlock>();
        for (var member : members) {
            var index = members.indexOf(member);
            var infoType = member instanceof SystemModel ? Names.SYSTEM_INFO : Names.OBSERVER_INFO;
            type.addField(infoType, "info" + index, Modifier.PRIVATE, Modifier.FINAL);
            var info = switch (member) {
                case SystemModel system -> info(elements, host, system, index);
                case ObserverModel observer -> observerInfo(elements, host, observer, index);
            };
            constructor.addStatement("info$L = $L", index, info);
            infos.add(CodeBlock.of("info$L", index));
        }
        return constructor
                .addStatement("members = $T.of($L)", List.class, CodeBlock.join(infos, ", "))
                .build();
    }

    // One use per (member, component), in member then first-use order: the hash of the component the member was
    // compiled against. A component of another compilation without descriptor has no hash, and no use.
    private static Method layouts(Elements elements, List<MemberModel> members, Map<TypeElement, Long> hashes) {
        var uses = new ArrayList<CodeBlock>();
        for (var member : members) {
            for (var component : member.usedComponents()) {
                var hash = hashes.get(component);
                if (hash != null) {
                    uses.add(CodeBlock.of(
                            "new $T($S, $S, $L)",
                            Names.LAYOUT_USE,
                            member.method().getSimpleName().toString(),
                            binaryName(elements, component),
                            LayoutHash.literal(hash)));
                }
            }
        }
        return Method.newBuilder("layouts")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.of(ClassName.of(List.class), Names.LAYOUT_USE))
                .addCode(CodeBlock.newBuilder()
                        .add("return $T.of(\n", List.class)
                        .indent()
                        .add(CodeBlock.join(uses, ",\n"))
                        .unindent()
                        .add(");\n")
                        .build())
                .build();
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

    // The systems the engine builds, in declaration order, each created inside its guard.
    private static Method create(
            Elements elements, List<MemberModel> members, List<SystemModel> systems, Map<String, String> slots) {
        var create = Method.newBuilder("create")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ArrayTypeName.of(Names.GENERATED_SYSTEM))
                .addParameter(Names.ENGINE_CONTEXT, "context");
        if (systems.isEmpty()) {
            return create.addStatement("return new $T[0]", Names.GENERATED_SYSTEM)
                    .build();
        }
        create.addStatement("var systems = new $T<$T>($L)", ArrayList.class, Names.GENERATED_SYSTEM, systems.size());
        for (var system : systems) {
            var index = members.indexOf(system);
            create.beginControlFlow("if (context.builds(info$L))", index);
            if (system.takesWorld()) {
                create.addStatement("var world = context.world()");
            }
            var named = new ArrayList<TypeElement>();
            system.components().forEach(parameter -> named.add(parameter.component()));
            named.addAll(system.filterOnly());
            var ids = ids(elements, named, create);
            if (system.buffered()) {
                create.addStatement("var commands = context.commands(info$L)", index);
            }
            create.addStatement("systems.add($L)", newSystem(elements, system, index, ids, slots));
            create.endControlFlow();
        }
        return create.addStatement("return systems.toArray(new $T[0])", Names.GENERATED_SYSTEM)
                .build();
    }

    // A member looks up the id of each component it names once, in its guard, so that a missing descriptor names the
    // member. Returns the local of each, by binary name.
    private static Map<String, String> ids(Elements elements, List<TypeElement> components, Method.Builder method) {
        var ids = new LinkedHashMap<String, String>();
        for (var component : components) {
            var binaryName = binaryName(elements, component);
            if (!ids.containsKey(binaryName)) {
                var id = "id" + ids.size();
                ids.put(binaryName, id);
                method.addStatement("int $L = context.componentId($S)", id, binaryName);
            }
        }
        return ids;
    }

    // A field and a method per value the members use, by binary name: the method resolves the value's descriptor once,
    // when the first built member that uses it asks, and keeps it. Engine build has compared the value's kind and
    // type with the descriptor's before calling create, and the descriptor's final class knows its slot's exact type.
    private static Map<String, String> slots(Elements elements, List<MemberModel> members, Type.Builder type) {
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
                if (slots.containsKey(binaryName)) {
                    continue;
                }
                var name = "value" + slots.size();
                slots.put(binaryName, name);
                type.addField(value.descriptor().annotated(Annotation.of(Names.NULLABLE_TYPE)), name, Modifier.PRIVATE)
                        .addMethod(Method.newBuilder(name)
                                .addModifiers(Modifier.PRIVATE)
                                .returns(value.descriptor())
                                .addParameter(Names.ENGINE_CONTEXT, "context")
                                .addStatement("var descriptor = $L", name)
                                .beginControlFlow("if (descriptor == null)")
                                .addStatement("descriptor = ($T) context.value($S)", value.descriptor(), binaryName)
                                .addStatement("$L = descriptor", name)
                                .endControlFlow()
                                .addStatement("return descriptor")
                                .build());
            }
        }
        return slots;
    }

    // The constructor, then the group type of a grouped system, then a copy for each of the aspect, the change
    // filters, the phase, the interval and the constraints that differ from the defaults: the component parameters,
    // no filter, the group's main phase, no interval and no constraint; then, always, the access. A standalone system
    // has a null group and no group type, flush flag, phase or constraint.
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
        if (group != null) {
            created = literalReachable(elements, group, host)
                    ? CodeBlock.of("$L.withGroupType($T.class)", created, ClassName.of(group))
                    : CodeBlock.of("$L.withGroupTypeFrom($T.class.getClassLoader())", created, systemsName(host));
        }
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
            Elements elements, SystemModel system, int index, Map<String, String> ids, Map<String, String> slots) {
        var arguments = new ArrayList<CodeBlock>();
        arguments.add(CodeBlock.of("info$L", index));
        arguments.add(CodeBlock.of("host()"));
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
            arguments.add(slot(elements, slots, provision.value()));
        }
        return CodeBlock.of("new $T($L)", SystemGenerator.name(system), CodeBlock.join(arguments, ", "));
    }

    // The observers the engine builds, in declaration order, each created inside its guard with the host instance of
    // the systems.
    private static Method observers(
            Elements elements, List<MemberModel> members, List<ObserverModel> observers, Map<String, String> slots) {
        var method = Method.newBuilder("observers")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ArrayTypeName.of(Names.GENERATED_OBSERVER))
                .addParameter(Names.ENGINE_CONTEXT, "context")
                .addStatement(
                        "var observers = new $T<$T>($L)", ArrayList.class, Names.GENERATED_OBSERVER, observers.size());
        for (var observer : observers) {
            var index = members.indexOf(observer);
            method.beginControlFlow("if (context.builds(info$L))", index);
            if (observer.takesWorld()) {
                method.addStatement("var world = context.world()");
            }
            var ids = ids(elements, ObserverGenerator.idComponents(observer), method);
            if (observer.buffered()) {
                method.addStatement("var commands = context.commands(info$L)", index);
            }
            method.addStatement("observers.add($L)", newObserver(elements, observer, index, ids, slots));
            method.endControlFlow();
        }
        return method.addStatement("return observers.toArray(new $T[0])", Names.GENERATED_OBSERVER)
                .build();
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
        arguments.add(CodeBlock.of("host()"));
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
            arguments.add(CodeBlock.of("commands"));
        }
        for (var parameter : member.stores()) {
            arguments.add(CodeBlock.of(
                    "new $T(context.stores(), context.storeComponentId(info$L, $S), $L, commands)",
                    SystemGenerator.storeName(parameter),
                    index,
                    binaryName(elements, parameter.component()),
                    parameter.read()));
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
            arguments.add(slot(elements, slots, parameter.value()));
        }
    }

    // A value's slot, through the contribution's method that resolves its descriptor once.
    private static CodeBlock slot(Elements elements, Map<String, String> slots, ValueModel value) {
        return CodeBlock.of("$L(context).slot()", slots.get(value.binaryName(elements)));
    }

    private static String binaryName(Elements elements, TypeElement type) {
        return elements.getBinaryName(type).toString();
    }

    private static ClassName systemsName(TypeElement host) {
        return ClassName.of(host).generatedName("Systems");
    }

    // A class literal of the group compiles in the host's contribution only when the group is in the host's module and
    // accessible from its package: public along its whole nesting, or not private in the same package. Otherwise the
    // contribution loads the group by name, which needs no access.
    private static boolean literalReachable(Elements elements, TypeElement group, TypeElement host) {
        if (!elements.getModuleOf(group).equals(elements.getModuleOf(host))) {
            return false;
        }
        var samePackage = elements.getPackageOf(group).equals(elements.getPackageOf(host));
        for (Element type = group; type instanceof TypeElement; type = type.getEnclosingElement()) {
            var modifiers = type.getModifiers();
            if (modifiers.contains(Modifier.PRIVATE)) {
                return false;
            }
            if (!modifiers.contains(Modifier.PUBLIC) && !samePackage) {
                return false;
            }
        }
        return true;
    }
}
