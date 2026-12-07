package be.imgn.ecs;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.internal.ApiAccess;
import be.imgn.ecs.internal.CommandBuffer;

/// A system's buffer of structural changes, applied at the end of its group's tick, or earlier at a [Flush].
///
/// A system receives its buffer as a parameter, and records entity creations and destructions on it, and component
/// adds and removes through the [Store] parameters of the same system: `positions.add(commands, entity, value)`.
/// During a tick the world's structure is frozen, so iteration never sees a table change under it; the buffers of a
/// group are applied in the group's system order, then in record order.
///
/// A buffer records only while its system runs. Every recording call, including the store calls that take the
/// buffer, throws [IllegalStateException] otherwise, before recording anything: a buffer kept by its host and used
/// by another system, of the same group or another, or between ticks, is refused.
///
/// A buffer also records the activation and deactivation of systems, applied with it in record order: a system
/// toggles systems this way during a tick, where [Activatable#activate()] and [Activatable#deactivate()] throw.
///
/// The world has a buffer of its own, [World#commands()], for code between ticks: it records while a [Cursor] opened
/// between ticks is open, and is applied when the last one returns.
///
/// @since 0.1.0
public final class Commands {

    static {
        ApiAccess.commands(new Access());
    }

    private final CommandBuffer buffer;

    private Commands(CommandBuffer buffer) {
        this.buffer = buffer;
    }

    /// Records the creation of an entity without components, and returns its provisional handle.
    ///
    /// The handle has bit 63 set, so it is never a real handle. Until the buffer is applied, it is accepted by this
    /// buffer's later calls and by the store calls taking this buffer, so the new entity can get its components;
    /// once the buffer is applied, the entity has a real handle and the provisional one is stale: [World] and
    /// [Store] reject provisional handles, and so does any buffer after the flush. A provisional handle stored in a
    /// component stays provisional.
    ///
    /// @return the provisional handle of the entity
    /// @throws IllegalStateException if the buffer's system is not running, or if the buffer already holds 2^31 − 1
    /// creations since its last flush
    /// @since 0.1.0
    public long create() {
        return buffer.create();
    }

    /// Records the spawn of an entity of a template, and returns its provisional handle, resolved at the flush in
    /// buffer order as [#create()]'s is.
    ///
    /// At the flush the entity is created straight in the template's table. The spawn and the adds and removes
    /// recorded after it on its provisional handle are applied together, as a creation and its run are: the entity
    /// is inserted into the table the run ends in, with the template's values, then the run's added values in
    /// record order, so a per-spawn overwrite costs no row move. The result is that of applying them one by one:
    /// in the round, `@OnCreate`, then the `@OnAdd` observers of each component, which see the overwritten values.
    /// If a relationship target of the template died since it was built, the relationship's [OnTargetDestroyed]
    /// policy applies to the spawned entity: `REMOVE` leaves the relationship out, `DESTROY_SOURCE` destroys
    /// the entity (and the later operations on it are skipped), `NONE` stores the relationship unlinked.
    ///
    /// @param template a template of this world
    /// @return the provisional handle of the entity
    /// @throws IllegalStateException if the buffer's system is not running, checked first, or if the buffer already
    /// holds 2^31 − 1 creations since its last flush
    /// @throws NullPointerException if `template` is `null`
    /// @throws IllegalArgumentException if another world built the template
    /// @since 0.1.0
    public long spawn(Template template) {
        return buffer.spawn(template);
    }

    /// Records the destruction of an entity, skipped at the flush if the entity is no longer alive by then.
    ///
    /// @param entity the entity's real handle, or a provisional handle of the current flush
    /// @throws IllegalStateException if the buffer's system is not running
    /// @throws IllegalArgumentException if a real handle is not alive, or if a provisional handle is stale
    /// @since 0.1.0
    public void destroy(long entity) {
        buffer.destroy(entity);
    }

    /// Records the activation of a system or of a host's systems, applied with the buffer in record order.
    ///
    /// @param target a handle of this engine
    /// @throws NullPointerException if `target` is `null`
    /// @throws IllegalStateException if the buffer's system is not running
    /// @throws IllegalArgumentException if `target` is a handle of another engine
    /// @since 0.1.0
    public void activate(Activatable target) {
        buffer.recordActivation(requireNonNull(target, "target"), true);
    }

    /// Records the deactivation of a system or of a host's systems, applied with the buffer in record order: until
    /// then, the target still runs.
    ///
    /// @param target a handle of this engine
    /// @throws NullPointerException if `target` is `null`
    /// @throws IllegalStateException if the buffer's system is not running
    /// @throws IllegalArgumentException if `target` is a handle of another engine
    /// @since 0.1.0
    public void deactivate(Activatable target) {
        buffer.recordActivation(requireNonNull(target, "target"), false);
    }

    /// Tells whether the buffer records, that is whether its system is running.
    boolean recording() {
        return buffer.recording();
    }

    // The engine's bridge to the constructor and the buffer, which are not part of the API.
    private static final class Access implements ApiAccess.CommandsAccess {
        @Override
        public Commands newCommands(CommandBuffer buffer) {
            return new Commands(buffer);
        }

        @Override
        public CommandBuffer buffer(Commands commands) {
            return commands.buffer;
        }
    }
}
