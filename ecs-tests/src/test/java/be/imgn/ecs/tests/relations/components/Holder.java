package be.imgn.ecs.tests.relations.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;

/// An accessor reference: checked and remapped, never indexed.
@Component
public interface Holder {

    /// Returns the holder.
    ///
    /// @return the holder
    @EntityRef
    long holder();

    /// Sets the holder.
    ///
    /// @param holder the holder
    void holder(long holder);
}
