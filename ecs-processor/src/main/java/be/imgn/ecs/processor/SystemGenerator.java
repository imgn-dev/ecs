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
/// component parameter, attached once per table and placed once per row; a `@Nullable` one only on the tables that
/// have its component, through a presence local per table, and `null` elsewhere. The system's `Commands`, stores and
/// queries, created by the contribution, are passed to every call as they are; each query is usable during the run
/// only, and its pool of cursors is reset after every call. A no-entity system calls its method once per run; an
/// interval system runs behind a clamped accumulator, with the interval's amount as its delta. A provider stores its
/// method's return value into its value's slot on each run; a consumer reads each value once per run, after the
/// interval check, into a local, and checks a non-`@Nullable` reference one for `null`.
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
        if (system.interval() > 0) {
            type.addField(PrimitiveTypeName.DOUBLE, "accumulator", Modifier.PRIVATE);
        }
        type.addMethod(constructor.build()).addMethod(run(system, components));
        return JavaFile.newBuilder(name.packageName(), type.build()).build();
    }

    // The queries become usable before the loop, are reset after each call, and become unusable after the loop, in a
    // finally, so that a system that throws leaves them unusable.
    private static Method run(SystemModel system, Map<TypeElement, Generated> components) {
        boolean interval = system.interval() > 0;
        var run = Method.newBuilder("run")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(PrimitiveTypeName.FLOAT, interval ? "tickDelta" : "delta");
        if (interval) {
            prelude(run, system);
        }
        read(run, system);
        var body = system.noEntity() ? call(system) : loop(system, components);
        var queries = system.queries().size();
        if (queries == 0) {
            return run.addCode(body).build();
        }
        for (int index = 0; index < queries; index++) {
            run.addStatement("$T.begin(q$L)", Names.QUERIES, index);
        }
        run.beginControlFlow("try").addCode(body).nextControlFlow("finally");
        for (int index = 0; index < queries; index++) {
            run.addStatement("$T.end(q$L)", Names.QUERIES, index);
        }
        return run.endControlFlow().build();
    }

    // The clamped accumulator of an interval system: it gains the tick's delta, up to twice the amount, and the system
    // runs at most once per tick, when it holds the amount, with the amount as its delta.
    private static void prelude(Method.Builder run, SystemModel system) {
        var amount = floatLiteral(system.interval());
        run.addStatement("accumulator = $T.min(accumulator + tickDelta, 2.0 * $L)", Math.class, amount)
                .beginControlFlow("if (accumulator < $L)", amount)
                .addStatement("return")
                .endControlFlow()
                .addStatement("accumulator -= $L", amount);
        if (system.parameters().stream().anyMatch(DeltaParameter.class::isInstance)) {
            run.addStatement("float delta = $L", amount);
        }
    }

    /// Returns a `float` literal that reads back to the same value.
    static String floatLiteral(float value) {
        return Float.toString(value) + "f";
    }

    // Each value a system consumes, read once per run into a local; a non-null reference one checked once.
    private static void read(Method.Builder run, SystemModel system) {
        var values = system.values();
        for (int index = 0; index < values.size(); index++) {
            var parameter = values.get(index);
            run.addStatement("var value$L = v$L.get()", index, index);
            if (!parameter.nullable() && !parameter.value().type().getKind().isPrimitive()) {
                run.beginControlFlow("if (value$L == null)", index)
                        .addStatement(
                                "throw new $T($S)",
                                IllegalStateException.class,
                                "Value " + parameter.value().annotation().getQualifiedName() + " has not been provided,"
                                        + " or its provider returned null: annotate the parameter @Nullable, or tick"
                                        + " the provider first")
                        .endControlFlow();
            }
        }
    }

    // A no-entity system: one call per run, whose return value a provider stores into its value's slot.
    private static CodeBlock call(SystemModel system) {
        var call = CodeBlock.of("host.$L($L)", system.method().getSimpleName().toString(), arguments(system));
        return system.provision() == null ? CodeBlock.of("$L;\n", call) : CodeBlock.of("slot.set($L);\n", call);
    }

    private static CodeBlock loop(SystemModel system, Map<TypeElement, Generated> components) {
        var parameters = system.components();
        var loop = CodeBlock.newBuilder()
                .beginControlFlow("for (int t = 0, count = tableCount; t < count; t++)")
                .addStatement("var table = tables[t]")
                .addStatement("int n = table.size()")
                .beginControlFlow("if (n == 0)")
                .addStatement("continue")
                .endControlFlow();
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
        if (system.parameters().stream().anyMatch(EntityIdParameter.class::isInstance)) {
            loop.addStatement("$T entities = table.entities()", ArrayTypeName.of(PrimitiveTypeName.LONG));
        }
        loop.beginControlFlow("for (int row = 0; row < n; row++)");
        for (int index = 0; index < parameters.size(); index++) {
            optional(loop, parameters.get(index), index, CodeBlock.of("c$L.$$row(row)", index));
        }
        for (int index = 0; index < parameters.size(); index++) {
            if (generated(components, parameters.get(index)).hasFields()) {
                optional(loop, parameters.get(index), index, CodeBlock.of("c$L.$$load()", index));
            }
        }
        loop.addStatement("host.$L($L)", system.method().getSimpleName().toString(), arguments(system));
        for (int index = 0; index < system.queries().size(); index++) {
            loop.addStatement("$T.reset(q$L)", Names.QUERIES, index);
        }
        for (int index = 0; index < parameters.size(); index++) {
            var parameter = parameters.get(index);
            if (generated(components, parameter).hasFields() && !parameter.read()) {
                optional(loop, parameter, index, CodeBlock.of("c$L.$$store()", index));
            }
        }
        return loop.endControlFlow().endControlFlow().build();
    }

    // A statement on a component, guarded by its presence local when the parameter is @Nullable.
    private static void optional(CodeBlock.Builder loop, ComponentParameter parameter, int index, CodeBlock statement) {
        if (parameter.nullable()) {
            loop.beginControlFlow("if (p$L)", index).addStatement(statement).endControlFlow();
        } else {
            loop.addStatement(statement);
        }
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
                        case EntityIdParameter _ -> CodeBlock.of("entities[row]");
                        case WorldParameter _ -> CodeBlock.of("world");
                        case CommandsParameter _ -> CodeBlock.of("commands");
                        case StoreParameter _ -> CodeBlock.of("s$L", store++);
                        case QueryParameter _ -> CodeBlock.of("q$L", query++);
                        case ValueParameter _ -> CodeBlock.of("value$L", value++);
                    });
        }
        return CodeBlock.join(arguments, ", ");
    }
}
