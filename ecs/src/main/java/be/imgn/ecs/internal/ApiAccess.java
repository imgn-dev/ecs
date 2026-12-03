package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkState;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Commands;
import java.lang.invoke.MethodHandles;
import org.jspecify.annotations.Nullable;

/// The engine's access to members of API types that are not part of the API.
///
/// [Commands] is final and has no public constructor, since a public one would expose this package's
/// [CommandBuffer]; its static initializer installs its bridge here instead. Reading the bridge initializes
/// `Commands` first, so the bridge is always installed.
public final class ApiAccess {

    private static @Nullable CommandsAccess commands;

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
            try {
                MethodHandles.lookup().ensureInitialized(Commands.class);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot initialize " + Commands.class.getName(), e);
            }
        }
        return requireNonNull(commands, "Commands did not install its bridge");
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
}
