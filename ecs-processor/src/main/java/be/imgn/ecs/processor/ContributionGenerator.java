package be.imgn.ecs.processor;

import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import be.imgn.ecs.processor.SystemParameter.StoreParameter;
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
/// buffer from the engine, and one store per store parameter, owned by that buffer.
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
        var ids = new LinkedHashMap<String, String>();
        for (var system : systems) {
            for (var parameter : system.parameters()) {
                TypeElement component;
                if (parameter instanceof ComponentParameter taken) {
                    component = taken.component();
                } else if (parameter instanceof StoreParameter store) {
                    component = store.component();
                } else {
                    continue;
                }
                var binaryName = binaryName(elements, component);
                if (!ids.containsKey(binaryName)) {
                    var id = "id" + ids.size();
                    ids.put(binaryName, id);
                    create.addStatement("int $L = context.componentId($S)", id, binaryName);
                }
            }
        }
        // The engine creates a buffer per system on its first call with the system's info.
        for (int index = 0; index < systems.size(); index++) {
            var system = systems.get(index);
            if (system.buffered()) {
                create.addStatement("var info$L = $L", index, info(elements, host, system, index))
                        .addStatement("var commands$L = context.commands(info$L)", index, index);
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

    private static CodeBlock info(Elements elements, TypeElement host, SystemModel system, int index) {
        var info = new ArrayList<CodeBlock>();
        info.add(CodeBlock.of("$S", binaryName(elements, host)));
        info.add(CodeBlock.of("$S", system.method().getSimpleName().toString()));
        info.add(CodeBlock.of("$L", index));
        info.add(CodeBlock.of("$S", binaryName(elements, system.group())));
        info.add(CodeBlock.of("$L", system.flush()));
        for (var parameter : system.components()) {
            info.add(CodeBlock.of("$S", binaryName(elements, parameter.component())));
        }
        return CodeBlock.of("new $T($L)", Names.SYSTEM_INFO, CodeBlock.join(info, ", "));
    }

    private static CodeBlock newSystem(
            Elements elements, TypeElement host, SystemModel system, int index, Map<String, String> ids) {
        var arguments = new ArrayList<CodeBlock>();
        arguments.add(system.buffered() ? CodeBlock.of("info$L", index) : info(elements, host, system, index));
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
                    "new $T(context.stores(), $L, $L, commands$L)",
                    SystemGenerator.storeName(parameter),
                    ids.get(binaryName(elements, parameter.component())),
                    parameter.read(),
                    index));
        }
        return CodeBlock.of("new $T($L)", SystemGenerator.name(system), CodeBlock.join(arguments, ", "));
    }

    private static String binaryName(Elements elements, TypeElement type) {
        return elements.getBinaryName(type).toString();
    }
}
