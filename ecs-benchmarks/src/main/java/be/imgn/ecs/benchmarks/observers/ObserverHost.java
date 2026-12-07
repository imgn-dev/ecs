package be.imgn.ecs.benchmarks.observers;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnCreate;
import be.imgn.ecs.OnDestroy;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.Without;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Life;
import be.imgn.ecs.benchmarks.components.LifeFields;
import be.imgn.ecs.benchmarks.components.Mote;
import be.imgn.ecs.benchmarks.components.MoteFields;
import be.imgn.ecs.benchmarks.components.Partner;
import be.imgn.ecs.benchmarks.components.PartnerFields;
import be.imgn.ecs.benchmarks.components.Speck;
import be.imgn.ecs.benchmarks.components.SpeckFields;
import be.imgn.ecs.benchmarks.components.Vigor;
import be.imgn.ecs.benchmarks.components.VigorFields;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The systems and observers of `ObserverBenchmark`: each tick, `expire` destroys the entities whose lifetime ends
/// and creates one in place of each through `Commands`; `scale` (`@OnAdd`) writes back the scale of every added
/// `Life`, `died` (`@OnDestroy`) reads the position of every destroyed `Mote`, `unlink` destroys a destroyed entity's
/// companion, and `born` (`@OnCreate`) counts the entities created empty, as the loop between ticks creates them.
@Singleton
final class ObserverHost {

    /// The number of ticks an entity lives: one in this many expires per tick.
    static final int LIFETIME = 100;

    private final Mote mote;
    private final Life life;
    private final Partner partner;
    private final MoteFields moteFields = new MoteFields();
    private final LifeFields lifeFields = new LifeFields();
    private final PartnerFields partnerFields = new PartnerFields();
    private int tick;
    private double sum;
    private int born;

    @Inject
    ObserverHost(World world) {
        mote = world.newValue(Mote.class);
        life = world.newValue(Life.class);
        partner = world.newValue(Partner.class);
    }

    /// Starts the next tick, which `expire` reads.
    void advance() {
        tick++;
    }

    int tick() {
        return tick;
    }

    double sum() {
        return sum;
    }

    /// Adds what a baseline computed inline to the sum the observers keep.
    void add(double value) {
        sum += value;
    }

    /// Counts an entity created empty, as `born` does, for the baselines that call it inline.
    void countBorn() {
        born++;
    }

    int bornCount() {
        return born;
    }

    @Groups.ObservedAccessor
    void expire(@Read Life current, @EntityId long entity, Commands commands, Store<Mote> motes, Store<Life> lives) {
        if (current.expires() == tick) {
            commands.destroy(entity);
            var fresh = commands.create();
            mote.x(tick);
            mote.y(-tick);
            life.expires(tick + LIFETIME);
            life.scale(1);
            motes.add(commands, fresh, mote);
            lives.add(commands, fresh, life);
        }
    }

    @Groups.ObservedField
    void expireFields(
            @Read LifeFields current,
            @EntityId long entity,
            Commands commands,
            Store<MoteFields> motes,
            Store<LifeFields> lives) {
        if (current.expires == tick) {
            commands.destroy(entity);
            var fresh = commands.create();
            moteFields.x = tick;
            moteFields.y = -tick;
            lifeFields.expires = tick + LIFETIME;
            lifeFields.scale = 1;
            motes.add(commands, fresh, moteFields);
            lives.add(commands, fresh, lifeFields);
        }
    }

    @Groups.CascadeAccessor
    void expireLinked(
            @Read Life current,
            @Read Partner linked,
            @EntityId long entity,
            Commands commands,
            Store<Mote> motes,
            Store<Life> lives,
            Store<Partner> partners) {
        if (current.expires() == tick) {
            commands.destroy(entity);
            var companion = commands.create();
            mote.x(tick);
            mote.y(-tick);
            motes.add(commands, companion, mote);
            var fresh = commands.create();
            life.expires(tick + LIFETIME);
            life.scale(1);
            partner.other(companion);
            motes.add(commands, fresh, mote);
            lives.add(commands, fresh, life);
            partners.add(commands, fresh, partner);
        }
    }

    @Groups.CascadeField
    void expireLinkedFields(
            @Read LifeFields current,
            @Read PartnerFields linked,
            @EntityId long entity,
            Commands commands,
            Store<MoteFields> motes,
            Store<LifeFields> lives,
            Store<PartnerFields> partners) {
        if (current.expires == tick) {
            commands.destroy(entity);
            var companion = commands.create();
            moteFields.x = tick;
            moteFields.y = -tick;
            motes.add(commands, companion, moteFields);
            var fresh = commands.create();
            lifeFields.expires = tick + LIFETIME;
            lifeFields.scale = 1;
            partnerFields.other = companion;
            motes.add(commands, fresh, moteFields);
            lives.add(commands, fresh, lifeFields);
            partners.add(commands, fresh, partnerFields);
        }
    }

    @OnAdd
    void scale(Life life) {
        life.scale(life.scale() * 2);
    }

    @OnAdd
    void scaleFields(LifeFields life) {
        life.scale *= 2;
    }

    @OnDestroy
    void died(@Read Mote mote, @EntityId long entity) {
        sum += mote.x() + entity;
    }

    @OnDestroy
    void diedFields(@Read MoteFields mote, @EntityId long entity) {
        sum += mote.x + entity;
    }

    @OnDestroy
    void unlink(@Read Partner partner, Commands commands) {
        commands.destroy(partner.other());
    }

    @OnDestroy
    void unlinkFields(@Read PartnerFields partner, Commands commands) {
        commands.destroy(partner.other);
    }

    // Entities created with components through Commands carry them when the creation is observed, so the exclusions
    // keep this observer to the empty entities of the loop between ticks.
    @OnCreate
    @Without({
        Mote.class,
        MoteFields.class,
        Life.class,
        LifeFields.class,
        Speck.class,
        SpeckFields.class,
        Vigor.class,
        VigorFields.class
    })
    void born() {
        born++;
    }
}
