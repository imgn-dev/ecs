package be.imgn.ecs.processor;

import be.imgn.gaia.processing.source.ClassName;

/// The names of the `ecs` and `inject` types the processor recognizes and the generated code refers to, by name
/// only: the processor depends on neither module.
final class Names {

    static final String COMPONENT = "be.imgn.ecs.Component";
    static final String GROUPING_ANNOTATION = "be.imgn.ecs.GroupingAnnotation";
    static final String READ = "be.imgn.ecs.Read";
    static final String DELTA = "be.imgn.ecs.Delta";
    static final String ENTITY_ID = "be.imgn.ecs.EntityId";
    static final String WORLD = "be.imgn.ecs.World";
    static final String COMMANDS = "be.imgn.ecs.Commands";
    static final String STORE = "be.imgn.ecs.Store";
    static final String FLUSH = "be.imgn.ecs.Flush";
    static final String INTERCEPTING_ANNOTATION = "be.imgn.inject.InterceptingAnnotation";
    static final String NULLABLE = "org.jspecify.annotations.Nullable";

    static final ClassName WORLD_TYPE = ClassName.bestGuess(WORLD);
    static final ClassName COMMANDS_TYPE = ClassName.bestGuess(COMMANDS);
    static final ClassName STORE_TYPE = ClassName.bestGuess(STORE);
    static final ClassName NULLABLE_TYPE = ClassName.bestGuess(NULLABLE);
    static final ClassName COLUMN_KIND = ClassName.of("be.imgn.ecs.spi", "ColumnKind");
    static final ClassName COMPONENT_DESCRIPTOR = ClassName.of("be.imgn.ecs.spi", "ComponentDescriptor");
    static final ClassName ENGINE_CONTEXT = ClassName.of("be.imgn.ecs.spi", "EngineContext");
    static final ClassName STORE_SUPPORT = ClassName.of("be.imgn.ecs.spi", "StoreSupport");
    static final ClassName GENERATED_SYSTEM = ClassName.of("be.imgn.ecs.spi", "GeneratedSystem");
    static final ClassName SYSTEM_CONTRIBUTION = ClassName.of("be.imgn.ecs.spi", "SystemContribution");
    static final ClassName SYSTEM_INFO = ClassName.of("be.imgn.ecs.spi", "SystemInfo");
    static final ClassName TABLE = ClassName.of("be.imgn.ecs.spi", "Table");
    static final ClassName INJECT = ClassName.of("be.imgn.inject", "Inject");
    static final ClassName INTO_SET = ClassName.of("be.imgn.inject", "IntoSet");
    static final ClassName PROVIDER = ClassName.of("be.imgn.inject", "Provider");

    private Names() {}
}
