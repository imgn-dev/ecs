package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `coordination`: eight no-op systems with no edge, the library's fixed cost.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface Coordination {}
