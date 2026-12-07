package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// The component whose events fire the observer tests' scripted observers: a field class.
@Component
public class Trigger {
    /// A number the scripted observers read.
    public int code;
}
