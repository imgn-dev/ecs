package be.imgn.ecs.processor;

import be.imgn.gaia.processing.source.Annotation;
import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.CodeBlock;
import be.imgn.gaia.processing.source.JavaFile;
import be.imgn.gaia.processing.source.Method;
import be.imgn.gaia.processing.source.Type;
import java.util.List;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;

/// Generates `$P$$Phase`, the descriptor of a phase annotation that inject contributes to the runtime's set of phase
/// descriptors: the phase, its group and its `before` and `after` entries, by binary name.
final class PhaseGenerator {

    private PhaseGenerator() {}

    /// Returns the name of the descriptor of a phase annotation.
    static ClassName name(TypeElement phase) {
        return ClassName.of(phase).generatedName("Phase");
    }

    /// Returns the source of the descriptor of a phase annotation.
    ///
    /// @param elements the element utilities, for binary names
    /// @param phase the phase annotation
    /// @param group its group annotation
    /// @param before its `before` entries
    /// @param after its `after` entries
    static JavaFile generate(
            Elements elements,
            TypeElement phase,
            TypeElement group,
            List<TypeElement> before,
            List<TypeElement> after) {
        var name = name(phase);
        var type = Type.newClassBuilder(name)
                .addAnnotation(Annotation.newBuilder(Names.INTO_SET)
                        .addMember("value", "$T.class", Names.PHASE_DESCRIPTOR)
                        .build())
                .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .superclass(Names.PHASE_DESCRIPTOR)
                .addMethod(Method.newConstructorBuilder()
                        .addAnnotation(Names.INJECT)
                        .addModifiers(Modifier.PUBLIC)
                        .addStatement(
                                "super($S, $S, $L, $L)",
                                binaryName(elements, phase),
                                binaryName(elements, group),
                                names(elements, before),
                                names(elements, after))
                        .build())
                .build();
        return JavaFile.newBuilder(name.packageName(), type).build();
    }

    private static CodeBlock names(Elements elements, List<TypeElement> types) {
        var names = types.stream()
                .map(type -> CodeBlock.of("$S", binaryName(elements, type)))
                .toList();
        return CodeBlock.of("$T.of($L)", List.class, CodeBlock.join(names, ", "));
    }

    private static String binaryName(Elements elements, TypeElement type) {
        return elements.getBinaryName(type).toString();
    }
}
