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
    static final String RELATION_STORE = "be.imgn.ecs.RelationStore";
    static final String ENTITY_REF = "be.imgn.ecs.EntityRef";
    static final String RELATION = "be.imgn.ecs.Relation";
    static final String FLUSH = "be.imgn.ecs.Flush";
    static final String QUERY = "be.imgn.ecs.Query";
    static final String WITH = "be.imgn.ecs.With";
    static final String WITHOUT = "be.imgn.ecs.Without";
    static final String WITH_ANY = "be.imgn.ecs.WithAny";
    static final String CHANGED = "be.imgn.ecs.Changed";
    static final String ADDED = "be.imgn.ecs.Added";
    static final String ASPECT_ANNOTATION = "be.imgn.ecs.AspectAnnotation";
    static final String PHASE_ANNOTATION = "be.imgn.ecs.PhaseAnnotation";
    static final String INTERVAL = "be.imgn.ecs.Interval";
    static final String BEFORE = "be.imgn.ecs.Before";
    static final String AFTER = "be.imgn.ecs.After";
    static final String BEFORE_LIST = "be.imgn.ecs.Before.List";
    static final String AFTER_LIST = "be.imgn.ecs.After.List";
    static final String STANDALONE = "be.imgn.ecs.Standalone";
    static final String READS = "be.imgn.ecs.Reads";
    static final String WRITES = "be.imgn.ecs.Writes";
    static final String PARALLEL = "be.imgn.ecs.Parallel";
    static final String VALUE_ANNOTATION = "be.imgn.ecs.ValueAnnotation";
    static final String ON_ADD = "be.imgn.ecs.OnAdd";
    static final String ON_REMOVE = "be.imgn.ecs.OnRemove";
    static final String ON_CREATE = "be.imgn.ecs.OnCreate";
    static final String ON_DESTROY = "be.imgn.ecs.OnDestroy";
    static final String CONDITIONING_ANNOTATION = "be.imgn.inject.ConditioningAnnotation";
    static final String INTERCEPTING_ANNOTATION = "be.imgn.inject.InterceptingAnnotation";
    static final String NULLABLE = "org.jspecify.annotations.Nullable";

    static final ClassName WORLD_TYPE = ClassName.bestGuess(WORLD);
    static final ClassName COMMANDS_TYPE = ClassName.bestGuess(COMMANDS);
    static final ClassName STORE_TYPE = ClassName.bestGuess(STORE);
    static final ClassName RELATION_STORE_TYPE = ClassName.bestGuess(RELATION_STORE);
    static final ClassName ON_TARGET_DESTROYED = ClassName.of("be.imgn.ecs", "OnTargetDestroyed");
    static final ClassName NULLABLE_TYPE = ClassName.bestGuess(NULLABLE);
    static final ClassName QUERY_TYPE = ClassName.bestGuess(QUERY);
    static final ClassName CURSOR_TYPE = ClassName.of("be.imgn.ecs", "Cursor");
    static final ClassName COLUMNS = ClassName.of("be.imgn.ecs.spi", "Columns");
    static final ClassName CURSORS = ClassName.of("be.imgn.ecs.spi", "Cursors");
    static final ClassName QUERIES = ClassName.of("be.imgn.ecs.spi", "Queries");
    static final ClassName STAMPS = ClassName.of("be.imgn.ecs.spi", "Stamps");
    static final ClassName COLUMN_KIND = ClassName.of("be.imgn.ecs.spi", "ColumnKind");
    static final ClassName COMPONENT_DESCRIPTOR = ClassName.of("be.imgn.ecs.spi", "ComponentDescriptor");
    static final ClassName ENGINE_CONTEXT = ClassName.of("be.imgn.ecs.spi", "EngineContext");
    static final ClassName STORE_SUPPORT = ClassName.of("be.imgn.ecs.spi", "StoreSupport");
    static final ClassName GENERATED_SYSTEM = ClassName.of("be.imgn.ecs.spi", "GeneratedSystem");
    static final ClassName GENERATED_OBSERVER = ClassName.of("be.imgn.ecs.spi", "GeneratedObserver");
    static final ClassName EVENT_BATCH = ClassName.of("be.imgn.ecs.spi", "EventBatch");
    static final ClassName SYSTEM_CONTRIBUTION = ClassName.of("be.imgn.ecs.spi", "SystemContribution");
    static final ClassName MEMBER_INFO = ClassName.of("be.imgn.ecs.spi", "MemberInfo");
    static final ClassName LAYOUT_USE = ClassName.of("be.imgn.ecs.spi", "LayoutUse");
    static final ClassName SYSTEM_INFO = ClassName.of("be.imgn.ecs.spi", "SystemInfo");
    static final ClassName SYSTEM_ACCESS = ClassName.of("be.imgn.ecs.spi", "SystemAccess");
    static final ClassName OBSERVER_INFO = ClassName.of("be.imgn.ecs.spi", "ObserverInfo");
    static final ClassName OBSERVER_EVENT = ClassName.of("be.imgn.ecs.spi", "ObserverEvent");
    static final ClassName PHASE_DESCRIPTOR = ClassName.of("be.imgn.ecs.spi", "PhaseDescriptor");
    static final ClassName ORDERING_CONSTRAINT = ClassName.of("be.imgn.ecs.spi", "OrderingConstraint");
    static final ClassName TABLE = ClassName.of("be.imgn.ecs.spi", "Table");
    static final ClassName FIELD_KIND = ClassName.of("be.imgn.ecs.spi", "FieldKind");
    static final ClassName SERIALIZED_FIELD = ClassName.of("be.imgn.ecs.spi", "SerializedField");
    static final ClassName SNAPSHOT_INPUT = ClassName.of("be.imgn.ecs.spi", "SnapshotInput");
    static final ClassName SNAPSHOTS = ClassName.of("be.imgn.ecs.spi", "Snapshots");
    static final ClassName VALUE_DESCRIPTOR = ClassName.of("be.imgn.ecs.spi", "ValueDescriptor");
    static final ClassName VALUE_USE = ClassName.of("be.imgn.ecs.spi", "ValueUse");
    static final ClassName OBJECT_VALUE = ClassName.of("be.imgn.ecs.spi", "ObjectValue");
    static final ClassName INJECT = ClassName.of("be.imgn.inject", "Inject");
    static final ClassName INTO_SET = ClassName.of("be.imgn.inject", "IntoSet");
    static final ClassName SINGLETON = ClassName.of("be.imgn.inject", "Singleton");
    static final ClassName PROVIDER = ClassName.of("be.imgn.inject", "Provider");

    private Names() {}
}
