package be.imgn.ecs.spi;

/// The world's padded change counter: [ChangeCounter] without
/// padding: the unpadded build's version (`-Punpadded`).
final class PaddedCounter extends ChangeCounter {}
