package be.imgn.ecs.tests.templates;

import be.imgn.ecs.Changed;
import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Commands;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnCreate;
import be.imgn.ecs.OnDestroy;
import be.imgn.ecs.OnRemove;
import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.Template;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.templates.components.Shell;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import org.jspecify.annotations.Nullable;

/// The template allocation workload: every tick a system destroys the shells it spawned the tick before and spawns a
/// batch of new ones from a template holding a `Shell` and a `ChildOf` under an anchor, each overwritten per spawn;
/// a change-filtered system sees every new shell and observers count every event. Between ticks, [#cast(World, Store)]
/// spawns one shell from the world, overwrites it and destroys it.
@Singleton
public final class Foundry {

    /// The shells spawned per tick.
    public static final int BATCH = 16;

    private final Shell value;
    private @Nullable Template shell;
    private int changed;
    private int created;
    private int added;
    private int removed;
    private int destroyed;
    private long calibers;

    /// Creates the host. Its template is built by [#prepare(World)], so engines that never run the workload create no
    /// entity.
    ///
    /// @param world the world, for the value shells are overwritten with
    @Inject
    public Foundry(World world) {
        value = world.newValue(Shell.class);
    }

    /// Creates the anchor and builds the template.
    ///
    /// @param world the world
    public void prepare(World world) {
        var parent = new ChildOf();
        parent.parent = world.create();
        shell = world.template().with(new Shell()).with(parent).build();
    }

    /// Spawns a shell between ticks, overwrites it in place and destroys it.
    ///
    /// @param world the world
    /// @param shells the world's store of shells
    public void cast(World world, Store<Shell> shells) {
        long entity = world.spawn(template());
        value.caliber = BATCH;
        shells.add(entity, value);
        world.destroy(entity);
    }

    /// Returns the counts: changed rows seen, then creations, additions, removals and destructions observed.
    ///
    /// @return the counts
    public int[] counts() {
        return new int[] {changed, created, added, removed, destroyed};
    }

    /// Returns the sum of the calibers the change-filtered system saw.
    ///
    /// @return the sum
    public long calibers() {
        return calibers;
    }

    private Template template() {
        var template = shell;
        if (template == null) {
            throw new IllegalStateException("The foundry is not prepared");
        }
        return template;
    }

    @Forge
    void churn(Commands commands, Store<Shell> shells, @With(Shell.class) Query live) {
        try (var cursor = live.cursor()) {
            while (cursor.next()) {
                commands.destroy(cursor.entity());
            }
        }
        var template = template();
        for (var i = 0; i < BATCH; i++) {
            long entity = commands.spawn(template);
            value.caliber = i;
            shells.add(commands, entity, value);
        }
    }

    @Forge
    @Changed(Shell.class)
    void inspect(@Read Shell shell) {
        changed++;
        calibers += shell.caliber;
    }

    @OnCreate
    void poured(@Read Shell shell) {
        created++;
    }

    @OnAdd
    void loaded(@Read Shell shell) {
        added++;
    }

    @OnRemove
    void spent(@Read Shell shell) {
        removed++;
    }

    @OnDestroy
    @With(Shell.class)
    void scrapped() {
        destroyed++;
    }
}
