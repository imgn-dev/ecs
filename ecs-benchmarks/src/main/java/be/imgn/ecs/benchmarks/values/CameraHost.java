package be.imgn.ecs.benchmarks.values;

import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Visible;
import be.imgn.ecs.benchmarks.components.VisibleFields;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import org.jspecify.annotations.Nullable;

/// The vision's `Culling` consumer in each shape, with a non-`@Nullable` and a `@Nullable` `Camera` value and their
/// providers; and the host-field variants, where a provider stores the camera into the shared [Holder] that the
/// consumer reads.
@Singleton
final class CameraHost {

    /// The camera every provider returns: its view covers half of `ObjectValueBenchmark`'s abscissae.
    static final Camera CAMERA = new Camera(50, 25);

    private final Holder holder;

    @Inject
    CameraHost(Holder holder) {
        this.holder = holder;
    }

    static boolean inView(float x, @Nullable Camera camera) {
        return camera == null || Math.abs(x - camera.x()) < camera.range();
    }

    @Groups.CameraAccessor
    @Provided.AccessorCamera
    Camera accessorCamera() {
        return CAMERA;
    }

    @Groups.CameraAccessor
    void cull(Visible visible, @Read Position position, @Provided.AccessorCamera Camera camera) {
        visible.visible(inView(position.x(), camera));
    }

    @Groups.CameraField
    @Provided.FieldCamera
    Camera fieldCamera() {
        return CAMERA;
    }

    @Groups.CameraField
    void cullFields(VisibleFields visible, @Read PositionFields position, @Provided.FieldCamera Camera camera) {
        visible.visible = inView(position.x, camera);
    }

    @Groups.NullableCameraAccessor
    @Provided.AccessorNullableCamera
    @Nullable
    Camera nullableAccessorCamera() {
        return CAMERA;
    }

    @Groups.NullableCameraAccessor
    void cullNullable(
            Visible visible, @Read Position position, @Provided.AccessorNullableCamera @Nullable Camera camera) {
        visible.visible(inView(position.x(), camera));
    }

    @Groups.NullableCameraField
    @Provided.FieldNullableCamera
    @Nullable
    Camera nullableFieldCamera() {
        return CAMERA;
    }

    @Groups.NullableCameraField
    void cullNullableFields(
            VisibleFields visible,
            @Read PositionFields position,
            @Provided.FieldNullableCamera @Nullable Camera camera) {
        visible.visible = inView(position.x, camera);
    }

    @Groups.CameraHostAccessor
    void holdAccessor() {
        holder.camera(CAMERA);
    }

    @Groups.CameraHostAccessor
    void cullHeld(Visible visible, @Read Position position) {
        visible.visible(inView(position.x(), holder.camera()));
    }

    @Groups.CameraHostField
    void holdField() {
        holder.camera(CAMERA);
    }

    @Groups.CameraHostField
    void cullHeldFields(VisibleFields visible, @Read PositionFields position) {
        visible.visible = inView(position.x, holder.camera());
    }
}
