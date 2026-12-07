package be.imgn.ecs.processor;

import be.imgn.gaia.processing.AnnotatedElements;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.Step;
import com.sun.source.tree.ClassTree;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.NestingKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;

/// Reports `@Component` on local classes, which javac never gives a processor as annotated elements: it scans the
/// trees of each root type for class declarations in method bodies, initializers and lambdas.
///
/// @param context the processing context
record LocalComponentStep(ProcessingContext context) implements Step {

    @Override
    public Set<String> annotations() {
        return Set.of();
    }

    @Override
    public boolean processesRootElements() {
        return true;
    }

    @Override
    public Set<? extends Element> process(AnnotatedElements elements) {
        Trees trees;
        try {
            trees = Trees.instance(context.environment());
        } catch (IllegalArgumentException e) {
            // Not javac: there are no trees to scan, and the compiler reports what it can.
            return Set.of();
        }
        for (var root : ElementFilter.typesIn(elements.rootElements())) {
            var path = trees.getPath(root);
            if (path != null) {
                new Scanner(trees).scan(path, null);
            }
        }
        return Set.of();
    }

    /// Finds the local classes annotated `@Component` in a tree.
    private final class Scanner extends TreePathScanner<Void, Void> {

        private final Trees trees;

        Scanner(Trees trees) {
            this.trees = trees;
        }

        @Override
        public Void visitClass(ClassTree tree, Void unused) {
            // Only an annotated class can be a component; skipping the others keeps getElement, which may attribute a
            // local or anonymous class early, away from every class that cannot matter.
            if (tree.getModifiers().getAnnotations().isEmpty()) {
                return super.visitClass(tree, null);
            }
            var element = trees.getElement(getCurrentPath());
            if (element instanceof TypeElement type
                    && type.getNestingKind() == NestingKind.LOCAL
                    && MoreElements.isAnnotatedWith(type, Names.COMPONENT)) {
                context.diagnostics()
                        .on(type)
                        .error("A local class cannot be a component, since $" + type.getSimpleName()
                                + "$$Impl cannot extend it: move " + type.getSimpleName() + " out of the method");
            }
            return super.visitClass(tree, null);
        }
    }
}
