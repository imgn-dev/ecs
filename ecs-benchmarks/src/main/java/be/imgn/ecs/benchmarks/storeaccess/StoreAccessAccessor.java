package be.imgn.ecs.benchmarks.storeaccess;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `StoreAccessBenchmark`'s accessor-shape system.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface StoreAccessAccessor {}
