package be.imgn.ecs.processor;

import be.imgn.ecs.processor.Components.Generated;
import be.imgn.ecs.processor.SystemParameter.CommandsParameter;
import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import be.imgn.ecs.processor.SystemParameter.DeltaParameter;
import be.imgn.ecs.processor.SystemParameter.EntityIdParameter;
import be.imgn.ecs.processor.SystemParameter.StoreParameter;
import be.imgn.ecs.processor.SystemParameter.WorldParameter;
import be.imgn.gaia.processing.source.ArrayTypeName;
import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.CodeBlock;
import be.imgn.gaia.processing.source.Field;
import be.imgn.gaia.processing.source.JavaFile;
import be.imgn.gaia.processing.source.Method;
import be.imgn.gaia.processing.source.PrimitiveTypeName;
import be.imgn.gaia.processing.source.Type;
import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;

/// Generates `$Host$$method$$System`, the loop of one system method over its matching tables: one `$C$$Impl` per
/// component parameter, attached once per table and placed once per row. The system's `Commands` and stores,
/// created by the contribution, are passed to every call as they are.
final class SystemGenerator {

    private SystemGenerator() {}

    /// Returns the name of the system class of a system method.
    static ClassName name(SystemModel system) {
        return ClassName.generatedName(system.method(), "System");
    }

    /// Returns the source of the system class of a system method.
    ///
    /// @param host the host class
    /// @param system the system method
    /// @param components what was generated for each component the system takes
    static JavaFile generate(TypeElement host, SystemModel system, Map<TypeElement, Generated> components) {
        var name = name(system);
        var hostType = ClassName.of(host);
        var type = Type.newClassBuilder(name)
                .addModifiers(Modifier.FINAL)
                .superclass(Names.GENERATED_SYSTEM)
                .addField(hostType, "host", Modifier.PRIVATE, Modifier.FINAL);
        var constructor = Method.newConstructorBuilder()
                .addParameter(Names.SYSTEM_INFO, "info")
                .addParameter(hostType, "host")
                .addStatement("super(info)")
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
        type.addMethod(constructor.build()).addMethod(run(system, components));
        return JavaFile.newBuilder(name.packageName(), type.build()).build();
    }

    private static Method run(SystemModel system, Map<TypeElement, Generated> components) {
        var parameters = system.components();
        var run = Method.newBuilder("run")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(PrimitiveTypeName.FLOAT, "delta")
                .beginControlFlow("for (int t = 0, count = tableCount; t < count; t++)")
                .addStatement("var table = tables[t]")
                .addStatement("int n = table.size()")
                .beginControlFlow("if (n == 0)")
                .addStatement("continue")
                .endControlFlow();
        for (int index = 0; index < parameters.size(); index++) {
            run.addStatement("c$L.$$attach(table, table.column(id$L))", index, index);
        }
        if (system.parameters().stream().anyMatch(EntityIdParameter.class::isInstance)) {
            run.addStatement("$T entities = table.entities()", ArrayTypeName.of(PrimitiveTypeName.LONG));
        }
        run.beginControlFlow("for (int row = 0; row < n; row++)");
        for (int index = 0; index < parameters.size(); index++) {
            run.addStatement("c$L.$$row(row)", index);
        }
        for (int index = 0; index < parameters.size(); index++) {
            if (generated(components, parameters.get(index)).hasFields()) {
                run.addStatement("c$L.$$load()", index);
            }
        }
        run.addStatement("host.$L($L)", system.method().getSimpleName().toString(), arguments(system));
        for (int index = 0; index < parameters.size(); index++) {
            var parameter = parameters.get(index);
            if (generated(components, parameter).hasFields() && !parameter.read()) {
                run.addStatement("c$L.$$store()", index);
            }
        }
        return run.endControlFlow().endControlFlow().build();
    }

    private static Generated generated(Map<TypeElement, Generated> components, ComponentParameter parameter) {
        return Objects.requireNonNull(components.get(parameter.component()));
    }

    /// Returns the name of the store class of a store parameter's component, `$C$$Store`.
    static ClassName storeName(StoreParameter parameter) {
        return ClassName.of(parameter.component()).generatedName("Store");
    }

    private static CodeBlock arguments(SystemModel system) {
        var arguments = new ArrayList<CodeBlock>();
        int component = 0;
        int store = 0;
        for (var parameter : system.parameters()) {
            arguments.add(
                    switch (parameter) {
                        case ComponentParameter _ -> CodeBlock.of("c$L", component++);
                        case DeltaParameter _ -> CodeBlock.of("delta");
                        case EntityIdParameter _ -> CodeBlock.of("entities[row]");
                        case WorldParameter _ -> CodeBlock.of("world");
                        case CommandsParameter _ -> CodeBlock.of("commands");
                        case StoreParameter _ -> CodeBlock.of("s$L", store++);
                    });
        }
        return CodeBlock.join(arguments, ", ");
    }
}
