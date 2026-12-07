package be.imgn.ecs.processor;

import be.imgn.gaia.processing.source.Annotation;
import be.imgn.gaia.processing.source.ArrayTypeName;
import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.CodeBlock;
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
/// parameters gets one query per parameter, built by the engine from the parameter's aspect.
final class ContributionGenerator {

    private ContributionGenerator() {}

    /// Returns the source of the contribution of a host.
    ///
    /// @param elements the element utilities, for binary names
    /// @param host the host class
    /// @param systems its system methods, in declaration order
    static JavaFile generate(Elements elements, TypeElement host, List<SystemModel> systems) {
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
                .addMethod(create(elements, host, systems))
                .build();
        return JavaFile.newBuilder(name.packageName(), type).build();
    }

    private static Method create(Elements elements, TypeElement host, List<SystemModel> systems) {
        var create = Method.newBuilder("create")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ArrayTypeName.of(Names.GENERATED_SYSTEM))
                .addParameter(Names.ENGINE_CONTEXT, "context")
                .addStatement("var host = provider.get()");
        if (systems.stream().anyMatch(SystemModel::takesWorld)) {
            create.addStatement("var world = context.world()");
        }
        // A store's component id is looked up per store, so that a missing descriptor names the system.
        var ids = new LinkedHashMap<String, String>();
        for (var system : systems) {
            for (var parameter : system.components()) {
                var binaryName = binaryName(elements, parameter.component());
                if (!ids.containsKey(binaryName)) {
                    var id = "id" + ids.size();
                    ids.put(binaryName, id);
                    create.addStatement("int $L = context.componentId($S)", id, binaryName);
                }
            }
        }
        // The engine creates a buffer per system on its first call with the system's info; queries name it too.
        for (int index = 0; index < systems.size(); index++) {
            var system = systems.get(index);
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
        for (int index = 0; index < systems.size(); index++) {
            created.add("$L,\n", newSystem(elements, host, systems.get(index), index, ids));
        }
        return create.addCode(created.unindent().add("};\n").build()).build();
    }

    // A system names its info in a local when its buffer or its queries are created with it.
    private static boolean namesInfo(SystemModel system) {
        return system.buffered() || !system.queries().isEmpty();
    }

    // The constructor, then a copy for each of the aspect, the phase, the interval and the constraints that differ
    // from the defaults: the component parameters, the group's main phase, no interval and no constraint. A
    // standalone system has a null group and no flush flag, phase or constraint.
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
        return created;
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
            Elements elements, TypeElement host, SystemModel system, int index, Map<String, String> ids) {
        var arguments = new ArrayList<CodeBlock>();
        arguments.add(namesInfo(system) ? CodeBlock.of("info$L", index) : info(elements, host, system, index));
        arguments.add(CodeBlock.of("host"));
        if (system.takesWorld()) {
            arguments.add(CodeBlock.of("world"));
        }
        for (var parameter : system.components()) {
            arguments.add(CodeBlock.of("$L", ids.get(binaryName(elements, parameter.component()))));
        }
        if (system.takesCommands()) {
            arguments.add(CodeBlock.of("commands$L", index));
        }
        for (var parameter : system.stores()) {
            arguments.add(CodeBlock.of(
                    "new $T(context.stores(), context.storeComponentId(info$L, $S), $L, commands$L)",
                    SystemGenerator.storeName(parameter),
                    index,
                    binaryName(elements, parameter.component()),
                    parameter.read(),
                    index));
        }
        for (var parameter : system.queries()) {
            var aspect = parameter.aspect();
            arguments.add(CodeBlock.of(
                    "context.query(info$L, $L, $L, $L)",
                    index,
                    names(elements, aspect.all()),
                    names(elements, aspect.none()),
                    names(elements, aspect.any())));
        }
        return CodeBlock.of("new $T($L)", SystemGenerator.name(system), CodeBlock.join(arguments, ", "));
    }

    private static String binaryName(Elements elements, TypeElement type) {
        return elements.getBinaryName(type).toString();
    }
}
