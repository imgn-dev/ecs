/// The components of the snapshot tests: every column kind in each shape, a tag, transient fields, a component and
/// a relationship left out of snapshots, a relationship kept unlinked, and the milestone's `SpriteTexture` and
/// `PhysicsHandle`. Only the snapshot tests use them, so no other test's observers see a load.
@NullMarked
package be.imgn.ecs.tests.snapshots.components;

import org.jspecify.annotations.NullMarked;
