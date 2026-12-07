package be.imgn.ecs.benchmarks.values;

import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Previous;
import be.imgn.ecs.benchmarks.components.PreviousFields;
import be.imgn.ecs.benchmarks.components.Sprite;
import be.imgn.ecs.benchmarks.components.SpriteFields;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The vision's `Interpolation` and `Sprites` pair, in each shape: a provider computing the render alpha and a
/// consumer interpolating every sprite between its previous and current positions with it; and the host-field
/// variants, where a provider stores a constant into the shared [Holder] that the consumer reads.
@Singleton
final class AlphaHost {

    /// The alpha the host-field variants' providers store.
    static final float HELD = 0.25f;

    private static final int FRAMES = 1024;

    private final Holder holder;
    private int frame;

    @Inject
    AlphaHost(Holder holder) {
        this.holder = holder;
    }

    /// The provider computation: the fraction of the frame to interpolate, cycling over 1,024 frames.
    float alpha() {
        frame = (frame + 1) % FRAMES;
        return (float) frame / FRAMES;
    }

    @Groups.AlphaAccessor
    @Provided.AccessorAlpha
    float accessorAlpha() {
        return alpha();
    }

    @Groups.AlphaAccessor
    void draw(Sprite sprite, @Read Position position, @Read Previous previous, @Provided.AccessorAlpha float alpha) {
        sprite.x(previous.x() + (position.x() - previous.x()) * alpha);
        sprite.y(previous.y() + (position.y() - previous.y()) * alpha);
    }

    @Groups.AlphaField
    @Provided.FieldAlpha
    float fieldAlpha() {
        return alpha();
    }

    @Groups.AlphaField
    void drawFields(
            SpriteFields sprite,
            @Read PositionFields position,
            @Read PreviousFields previous,
            @Provided.FieldAlpha float alpha) {
        sprite.x = previous.x + (position.x - previous.x) * alpha;
        sprite.y = previous.y + (position.y - previous.y) * alpha;
    }

    @Groups.AlphaHostAccessor
    void holdAccessor() {
        holder.alpha(HELD);
    }

    @Groups.AlphaHostAccessor
    void drawHeld(Sprite sprite, @Read Position position, @Read Previous previous) {
        draw(sprite, position, previous, holder.alpha());
    }

    @Groups.AlphaHostField
    void holdField() {
        holder.alpha(HELD);
    }

    @Groups.AlphaHostField
    void drawHeldFields(SpriteFields sprite, @Read PositionFields position, @Read PreviousFields previous) {
        drawFields(sprite, position, previous, holder.alpha());
    }
}
