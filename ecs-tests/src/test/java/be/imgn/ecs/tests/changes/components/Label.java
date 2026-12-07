package be.imgn.ecs.tests.changes.components;

/// A label: equal labels may be distinct instances, which a comparing write tells apart.
///
/// @param text the text of the label
public record Label(String text) {}
