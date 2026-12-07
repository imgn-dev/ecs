package be.imgn.ecs.tests.relations.components;

import be.imgn.ecs.Component;

/// A label: only entities with one are recorded by the recording observers, so other tests' worlds never reach them.
@Component
public class Ident {

    /// The label.
    public int id;
}
