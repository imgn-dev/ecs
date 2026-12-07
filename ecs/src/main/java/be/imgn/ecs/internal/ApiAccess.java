package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkState;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Cursor;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Query;
import be.imgn.ecs.Template;
import be.imgn.ecs.spi.Columns;
import be.imgn.ecs.spi.Table;
import java.lang.annotation.Annotation;
import java.lang.invoke.MethodHandles;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadFactory;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/// The engine's access to members of API types that are not part of the API.
///
/// [Commands], [Query], [Cursor], [Template] and [EngineConfig] are final and have no public constructor, since a
/// public one would
/// expose this package's types; each one's static initializer installs its bridge here instead. Reading a bridge
/// initializes its class first, so the bridge is always installed.
public final class ApiAccess {

    private static @Nullable CommandsAccess commands;
    private static @Nullable QueryAccess queries;
    private static @Nullable CursorAccess cursors;
    private static @Nullable TemplateAccess templates;
    private static @Nullable ConfigAccess configs;

    private ApiAccess() {}

    /// Installs the bridge to [Commands]; called once, by its static initializer.
    ///
    /// @param access the bridge
    public static void commands(CommandsAccess access) {
        checkState(commands == null, "The Commands bridge is already installed");
        commands = requireNonNull(access, "access");
    }

    /// Returns the bridge to [Commands], initializing that class first if needed.
    static CommandsAccess commands() {
        if (commands == null) {
            initialize(Commands.class);
        }
        return requireNonNull(commands, "Commands did not install its bridge");
    }

    /// Installs the bridge to [Query]; called once, by its static initializer.
    ///
    /// @param access the bridge
    public static void queries(QueryAccess access) {
        checkState(queries == null, "The Query bridge is already installed");
        queries = requireNonNull(access, "access");
    }

    /// Returns the bridge to [Query], initializing that class first if needed.
    ///
    /// @return the bridge
    public static QueryAccess queries() {
        if (queries == null) {
            initialize(Query.class);
        }
        return requireNonNull(queries, "Query did not install its bridge");
    }

    /// Installs the bridge to [Cursor]; called once, by its static initializer.
    ///
    /// @param access the bridge
    public static void cursors(CursorAccess access) {
        checkState(cursors == null, "The Cursor bridge is already installed");
        cursors = requireNonNull(access, "access");
    }

    /// Returns the bridge to [Cursor], initializing that class first if needed.
    ///
    /// @return the bridge
    public static CursorAccess cursors() {
        if (cursors == null) {
            initialize(Cursor.class);
        }
        return requireNonNull(cursors, "Cursor did not install its bridge");
    }

    /// Installs the bridge to [Template]; called once, by its static initializer.
    ///
    /// @param access the bridge
    public static void templates(TemplateAccess access) {
        checkState(templates == null, "The Template bridge is already installed");
        templates = requireNonNull(access, "access");
    }

    /// Returns the bridge to [Template], initializing that class first if needed.
    static TemplateAccess templates() {
        if (templates == null) {
            initialize(Template.class);
        }
        return requireNonNull(templates, "Template did not install its bridge");
    }

    /// Installs the bridge to [EngineConfig]; called once, by its static initializer.
    ///
    /// @param access the bridge
    public static void configs(ConfigAccess access) {
        checkState(configs == null, "The EngineConfig bridge is already installed");
        configs = requireNonNull(access, "access");
    }

    /// Returns the bridge to [EngineConfig], initializing that class first if needed.
    static ConfigAccess configs() {
        if (configs == null) {
            initialize(EngineConfig.class);
        }
        return requireNonNull(configs, "EngineConfig did not install its bridge");
    }

    private static void initialize(Class<?> type) {
        try {
            MethodHandles.lookup().ensureInitialized(type);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot initialize " + type.getName(), e);
        }
    }

    /// The members of [Commands] the engine uses.
    public interface CommandsAccess {

        /// Creates the API view of a buffer.
        ///
        /// @param buffer the buffer
        /// @return its view
        Commands newCommands(CommandBuffer buffer);

        /// Returns the buffer behind an API view.
        ///
        /// @param commands the view
        /// @return its buffer
        CommandBuffer buffer(Commands commands);
    }

    /// The settings of [EngineConfig] the engine reads, which have no public getter.
    public interface ConfigAccess {

        /// Returns the factory of the worker threads.
        ///
        /// @param config the configuration
        /// @return the factory, or `null` for no worker
        @Nullable
        ThreadFactory threadFactory(EngineConfig config);

        /// Returns the number of workers.
        ///
        /// @param config the configuration
        /// @return the count, or -1 for one less than the available processors, read when the engine is built
        int workerCount(EngineConfig config);

        /// Returns the groups whose parallelism the configuration overrides.
        ///
        /// @param config the configuration
        /// @return whether each group runs in parallel, by its annotation's binary name; unmodifiable
        Map<String, Boolean> parallel(EngineConfig config);

        /// Returns the host filter, the composition of every filter set.
        ///
        /// @param config the configuration
        /// @return the filter on host classes, or `null` when none is set and every host passes
        @Nullable
        Predicate<? super Class<?>> hostFilter(EngineConfig config);

        /// Returns the group filter, the composition of every filter set.
        ///
        /// @param config the configuration
        /// @return the filter on group annotations, or `null` when none is set and every group passes
        @Nullable
        Predicate<? super Class<? extends Annotation>> groupFilter(EngineConfig config);

        /// Returns the groups that must have a built system.
        ///
        /// @param config the configuration
        /// @return the required groups; unmodifiable
        Set<Class<? extends Annotation>> requiredGroups(EngineConfig config);
    }

    /// The members of [Template] the engine uses.
    public interface TemplateAccess {

        /// Creates the API view of a template.
        ///
        /// @param state the template's state
        /// @return its view
        Template newTemplate(TemplateState state);

        /// Returns the state behind an API view.
        ///
        /// @param template the view
        /// @return its state
        TemplateState state(Template template);
    }

    /// The members of [Query] the engine uses.
    public interface QueryAccess {

        /// Creates the API view of a query.
        ///
        /// @param state the query's state
        /// @return its view
        Query newQuery(QueryState state);

        /// Returns the state behind an API view.
        ///
        /// @param query the view
        /// @return its state
        QueryState state(Query query);
    }

    /// The members of [Cursor] the engine and the generated code use.
    public interface CursorAccess {

        /// Creates a cursor over a query.
        ///
        /// @param query the query's state
        /// @param slot the cursor's slot in the query's pool, or `-1` for a dedicated cursor
        /// @return the cursor
        Cursor newCursor(QueryState query, int slot);

        /// Opens a pooled cursor the query just handed out, before its first row.
        ///
        /// @param cursor the cursor
        void issue(Cursor cursor);

        /// Returns the table of the row a cursor is positioned on.
        ///
        /// @param cursor the cursor
        /// @return its table
        /// @throws IllegalStateException if the cursor is not positioned on a row
        Table table(Cursor cursor);

        /// Returns the column holder of the table a cursor is positioned in.
        ///
        /// @param cursor the cursor
        /// @return the holder, the table's current one
        /// @throws IllegalStateException if the cursor is not positioned on a row
        Columns columns(Cursor cursor);

        /// Returns the row a cursor is positioned on, unchecked.
        ///
        /// @param cursor the cursor
        /// @return its row
        int row(Cursor cursor);
    }
}
