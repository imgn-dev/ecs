package be.imgn.ecs.processor;

import be.imgn.ecs.processor.ComponentModel.Relation;
import be.imgn.ecs.processor.ComponentModel.SerializedColumn;
import be.imgn.gaia.processing.Diagnostics;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.Visibility;
import be.imgn.gaia.processing.source.CodeBlock;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.ExecutableType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import org.jspecify.annotations.Nullable;

/// Checks a `@Component` type and builds its model: its stored members in layout order, how generated code reaches
/// each, and its constructor.
final class ComponentModeler {

    /// The longest string a class-file constant holds, in modified UTF-8 bytes.
    private static final int MAX_CONSTANT_LENGTH = 65_535;

    private final ProcessingContext context;
    private final Elements elements;
    private final Types types;
    private final Diagnostics diagnostics;

    ComponentModeler(ProcessingContext context) {
        this.context = context;
        this.elements = context.elements();
        this.types = context.types();
        this.diagnostics = context.diagnostics();
    }

    /// Returns the model of a component, or empty after reporting its errors.
    Optional<ComponentModel> model(TypeElement component) {
        var problem = kindProblem(component);
        if (problem == null) {
            problem = declarationProblem(component);
        }
        if (problem != null) {
            diagnostics.on(component).error(problem);
            return Optional.empty();
        }
        var errors = new Errors(component);
        var layoutTypes = layoutTypes(component);
        checkNames(component, layoutTypes, errors);
        checkImplementable(component, layoutTypes, errors);
        var members = members(component, layoutTypes, errors);
        checkMembers(component, members, errors);
        var arguments = constructorArguments(component, errors);
        var relation = relation(component, members, errors);
        boolean serialized = context.annotation(component, Names.COMPONENT)
                .map(reader -> reader.value("serialized", Boolean.class))
                .orElse(true);
        // A member already reported (an inaccessible or unresolved type) is not reported again as unserializable.
        var serializedColumns = serialized && errors.count == 0
                ? serializedColumns(component, members, relation, errors)
                : List.<SerializedColumn>of();
        // An @EntityRef member's line ends with a ref token, so that a module compiled against another sees the flag.
        var layout = members.stream()
                .map(member -> member.shape() + " " + member.name() + " "
                        + member.column().kind() + " " + TypeNames.layoutName(member.type())
                        + (member.entityRef() ? " ref" : ""))
                .collect(Collectors.joining("\n"));
        if (constantLength(layout) > MAX_CONSTANT_LENGTH) {
            errors.report(
                    component,
                    "The layout of " + component.getSimpleName() + " is longer than the 65,535 bytes"
                            + " of a class-file constant: split the component");
        }
        if (errors.count > 0) {
            return Optional.empty();
        }
        return Optional.of(
                new ComponentModel(component, members, arguments, layout, relation, serialized, serializedColumns));
    }

    private static @Nullable String kindProblem(TypeElement component) {
        var name = component.getSimpleName();
        return switch (component.getKind()) {
            case ANNOTATION_TYPE -> "An annotation type cannot be a component";
            case RECORD -> "A component cannot be final, and the record " + name + " is implicitly final";
            case ENUM -> "A component cannot be final, and the enum " + name + " is implicitly final";
            default -> null;
        };
    }

    private @Nullable String declarationProblem(TypeElement component) {
        var name = component.getSimpleName();
        var supertype = componentSupertype(component.asType(), new HashSet<>());
        String problem = null;
        if (component.getModifiers().contains(Modifier.FINAL)) {
            problem = "A component cannot be final, since $" + name + "$$Impl extends it: remove final from " + name;
        } else if (component.getModifiers().contains(Modifier.SEALED)) {
            problem = "A component cannot be sealed, since $" + name + "$$Impl extends it";
        } else if (!component.getTypeParameters().isEmpty()) {
            problem = "A component cannot be generic";
        } else if (MoreElements.isInnerClass(component)) {
            problem = "A component cannot be an inner class: make " + name + " static";
        } else if (MoreElements.effectiveVisibility(component) == Visibility.PRIVATE) {
            problem = "A component cannot be private, since $" + name + "$$Impl extends it";
        } else if (supertype != null) {
            problem = "A component cannot extend or implement another component, and " + name + " is a subtype of "
                    + supertype;
        }
        return problem;
    }

    private @Nullable String componentSupertype(TypeMirror type, Set<String> visited) {
        for (var supertype : types.directSupertypes(type)) {
            if (supertype.getKind() != TypeKind.DECLARED) {
                continue;
            }
            var element = (TypeElement) ((DeclaredType) supertype).asElement();
            if (!visited.add(element.getQualifiedName().toString())) {
                continue;
            }
            if (MoreElements.isAnnotatedWith(element, Names.COMPONENT)) {
                return element.getQualifiedName().toString();
            }
            var found = componentSupertype(supertype, visited);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    // The superclass chain from the topmost class below Object, then the interfaces depth-first, each after its
    // superinterfaces, for each class of the chain and the component in turn, then the component.
    private List<TypeElement> layoutTypes(TypeElement component) {
        var chain = new ArrayList<TypeElement>();
        for (var type = superclass(component); type != null; type = superclass(type)) {
            chain.addFirst(type);
        }
        var interfaces = new LinkedHashSet<TypeElement>();
        Stream.concat(chain.stream(), Stream.of(component))
                .forEach(type -> type.getInterfaces().forEach(supertype -> addInterface(supertype, interfaces)));
        var all = new ArrayList<TypeElement>(chain);
        all.addAll(interfaces);
        all.add(component);
        return all;
    }

    private static @Nullable TypeElement superclass(TypeElement type) {
        var superclass = type.getSuperclass();
        if (superclass.getKind() != TypeKind.DECLARED) {
            return null;
        }
        var element = (TypeElement) ((DeclaredType) superclass).asElement();
        return element.getQualifiedName().contentEquals("java.lang.Object") ? null : element;
    }

    private static void addInterface(TypeMirror type, Set<TypeElement> interfaces) {
        if (type.getKind() != TypeKind.DECLARED) {
            return;
        }
        var element = (TypeElement) ((DeclaredType) type).asElement();
        if (interfaces.contains(element)) {
            return;
        }
        element.getInterfaces().forEach(supertype -> addInterface(supertype, interfaces));
        interfaces.add(element);
    }

    private void checkNames(TypeElement component, List<TypeElement> layoutTypes, Errors errors) {
        var fields = layoutTypes.stream().flatMap(type -> ElementFilter.fieldsIn(type.getEnclosedElements()).stream());
        var methods = context.methods(component).stream();
        Stream.concat(fields, methods)
                .filter(member -> member.getSimpleName().toString().startsWith("$"))
                .forEach(member -> errors.report(
                        member,
                        "The name of " + describe(member) + " starts with $,"
                                + " which only generated members may do: rename it"));
    }

    // Package-private abstract methods of a superclass in another package are not inherited, so nothing in the
    // component's package can implement them unless a class of their package does.
    private void checkImplementable(TypeElement component, List<TypeElement> layoutTypes, Errors errors) {
        var chain = layoutTypes.stream()
                .filter(type -> type.getKind() == ElementKind.CLASS)
                .toList();
        var componentPackage = MoreElements.packageOf(component);
        for (int index = 0; index < chain.size() - 1; index++) {
            var type = chain.get(index);
            if (MoreElements.packageOf(type).equals(componentPackage)) {
                continue;
            }
            var below = chain.subList(index + 1, chain.size());
            ElementFilter.methodsIn(type.getEnclosedElements()).stream()
                    .filter(method -> method.getModifiers().contains(Modifier.ABSTRACT)
                            && MoreElements.visibility(method) == Visibility.PACKAGE)
                    .filter(method -> !isImplemented(method, below))
                    .forEach(method -> errors.report(
                            component,
                            "$" + component.getSimpleName() + "$$Impl cannot"
                                    + " implement the package-private abstract method " + describe(method)
                                    + " of another package: make it protected or public"));
        }
    }

    private boolean isImplemented(ExecutableElement method, List<TypeElement> below) {
        return below.stream()
                .flatMap(type -> ElementFilter.methodsIn(type.getEnclosedElements()).stream()
                        .filter(candidate -> !candidate.getModifiers().contains(Modifier.ABSTRACT))
                        .filter(candidate -> elements.overrides(candidate, method, type)))
                .findAny()
                .isPresent();
    }

    private List<Member> members(TypeElement component, List<TypeElement> layoutTypes, Errors errors) {
        var pairs = accessorPairs(component, errors);
        // The names more than one field of these types declare, static fields and interface constants included.
        var shadowed = layoutTypes.stream()
                .flatMap(type -> ElementFilter.fieldsIn(type.getEnclosedElements()).stream())
                .collect(Collectors.groupingBy(field -> field.getSimpleName().toString(), Collectors.counting()))
                .entrySet()
                .stream()
                .filter(entry -> entry.getValue() > 1)
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
        var members = new ArrayList<Member>();
        for (var type : layoutTypes) {
            ElementFilter.fieldsIn(type.getEnclosedElements()).stream()
                    .filter(field -> !field.getModifiers().contains(Modifier.STATIC))
                    .sorted(Comparator.comparing(field -> field.getSimpleName().toString()))
                    .forEach(field -> members.add(field(component, field, members.size(), shadowed, errors)));
            pairs.getOrDefault(type, List.of()).stream()
                    .sorted(Comparator.comparing(
                            pair -> pair.getter().getSimpleName().toString()))
                    .forEach(pair -> members.add(accessor(component, pair, members.size(), errors)));
        }
        return members;
    }

    // The abstract methods by the type declaring each getter, paired by name and type.
    private Map<TypeElement, List<Pair>> accessorPairs(TypeElement component, Errors errors) {
        var container = (DeclaredType) component.asType();
        var getters = new ArrayList<ExecutableElement>();
        var setters = new ArrayList<ExecutableElement>();
        for (var method : context.abstractMethods(component)) {
            var type = (ExecutableType) types.asMemberOf(container, method);
            if (!method.getTypeParameters().isEmpty()) {
                errors.report(method, "The generic abstract method " + describe(method) + " is not an accessor");
            } else if (type.getParameterTypes().isEmpty()
                    && type.getReturnType().getKind() != TypeKind.VOID) {
                getters.add(method);
            } else if (type.getParameterTypes().size() == 1
                    && type.getReturnType().getKind() == TypeKind.VOID) {
                setters.add(method);
            } else {
                errors.report(
                        method,
                        "The abstract method " + describe(method) + " is not an accessor: a component's"
                                + " abstract methods are accessor pairs, T x() with void x(T)");
            }
        }
        var pairs = new LinkedHashMap<TypeElement, List<Pair>>();
        for (var getter : getters) {
            var type = ((ExecutableType) types.asMemberOf(container, getter)).getReturnType();
            var setter = setters.stream()
                    .filter(candidate -> candidate.getSimpleName().equals(getter.getSimpleName()))
                    .filter(candidate -> types.isSameType(parameterType(container, candidate), type))
                    .findFirst();
            if (setter.isEmpty()) {
                errors.report(
                        getter,
                        "The getter " + describe(getter) + " has no setter: add void " + getter.getSimpleName() + "("
                                + type + ")");
                continue;
            }
            setters.remove(setter.get());
            pairs.computeIfAbsent(MoreElements.enclosingType(getter).orElseThrow(), key -> new ArrayList<>())
                    .add(new Pair(getter, setter.get(), type));
        }
        setters.forEach(setter -> errors.report(
                setter,
                "The setter " + describe(setter) + " has no getter: add " + parameterType(container, setter) + " "
                        + setter.getSimpleName() + "()"));
        pairs.values()
                .forEach(list -> list.forEach(pair -> {
                    checkThrows(pair, errors);
                    checkRaw(pair, errors);
                }));
        return pairs;
    }

    private TypeMirror parameterType(DeclaredType container, ExecutableElement setter) {
        return ((ExecutableType) types.asMemberOf(container, setter))
                .getParameterTypes()
                .getFirst();
    }

    // Overriding an accessor declared with a raw type repeats the raw type in $C$$Impl, so javac warns about code the
    // user cannot edit, which fails builds under -Werror.
    private void checkRaw(Pair pair, Errors errors) {
        if (isRaw(pair.getter().getReturnType())
                || isRaw(pair.setter().getParameters().getFirst().asType())) {
            errors.report(
                    pair.getter(),
                    "The accessor " + describe(pair.getter()) + " uses a raw type, which the generated implementation"
                            + " would repeat: give the type its arguments");
        }
    }

    private static boolean isRaw(TypeMirror type) {
        if (type instanceof ArrayType array) {
            return isRaw(array.getComponentType());
        }
        return type instanceof DeclaredType declared
                && declared.getTypeArguments().isEmpty()
                && !((TypeElement) declared.asElement()).getTypeParameters().isEmpty();
    }

    private void checkThrows(Pair pair, Errors errors) {
        Stream.of(pair.getter(), pair.setter())
                .filter(method -> method.getThrownTypes().stream().anyMatch(this::isChecked))
                .forEach(method -> errors.report(
                        method,
                        "The accessor " + describe(method) + " declares checked"
                                + " exceptions, which the value copy cannot handle: remove them"));
    }

    private FieldMember field(
            TypeElement component, VariableElement field, int index, Set<String> shadowed, Errors errors) {
        if (field.getModifiers().contains(Modifier.FINAL)) {
            errors.report(
                    field,
                    "A component cannot have a final instance field, since every instance holds the"
                            + " values of whichever entity it is placed on: remove final from " + describe(field));
        }
        var type = context.asMemberOf((DeclaredType) component.asType(), field);
        checkType(component, field, field.asType(), type, errors);
        var packageName = packageName(component);
        var declaring = MoreElements.enclosingType(field).orElseThrow();
        // A field whose name another field of the component's types also declares may be hidden (by a static field
        // below its class) or ambiguous (with an interface constant), so generated code cannot name it: the handle
        // reaches it in its own class.
        boolean handle = !isReachable(field, packageName)
                || shadowed.contains(field.getSimpleName().toString());
        if (!sameModule(declaring, component)) {
            errors.report(
                    field,
                    "The field " + describe(field) + " is declared in another module, which generated"
                            + " code cannot reach without opening its package");
        } else if (handle && !MoreElements.isAccessible(declaring, packageName)) {
            errors.report(
                    field,
                    "The field " + describe(field) + " needs a VarHandle, and its class " + declaring.getQualifiedName()
                            + " cannot be named from package " + packageName);
        }
        boolean entityRef = entityRef(field, errors);
        return new FieldMember(index, field, type, column(type, handle), handle, entityRef);
    }

    private AccessorMember accessor(TypeElement component, Pair pair, int index, Errors errors) {
        checkType(component, pair.getter(), pair.getter().getReturnType(), pair.type(), errors);
        var packageName = packageName(component);
        boolean handles = !isReachable(pair.getter(), packageName) || !isReachable(pair.setter(), packageName);
        if (handles) {
            // One error per pair: the getter and the setter are usually declared together.
            Stream.of(pair.getter(), pair.setter())
                    .filter(method -> !handleProblem(component, method).isEmpty())
                    .findFirst()
                    .ifPresent(method -> errors.report(method, handleProblem(component, method)));
        }
        entityRef(pair.setter(), errors);
        boolean entityRef = entityRef(pair.getter(), errors);
        return new AccessorMember(
                index, pair.getter(), pair.setter(), pair.type(), column(pair.type(), false), handles, entityRef);
    }

    private String handleProblem(TypeElement component, ExecutableElement method) {
        var declaring = MoreElements.enclosingType(method).orElseThrow();
        var packageName = packageName(component);
        if (!sameModule(declaring, component)) {
            return "The protected accessor " + describe(method) + " is declared in another module, which the value copy"
                    + " cannot call without opening its package";
        } else if (!MoreElements.isAccessible(declaring, packageName)) {
            return "The accessor " + describe(method) + " needs a MethodHandle, and its class "
                    + declaring.getQualifiedName() + " cannot be named from package " + packageName;
        }
        return "";
    }

    private void checkType(
            TypeElement component, Element member, TypeMirror declared, TypeMirror resolved, Errors errors) {
        var declaring = MoreElements.enclosingType(member).orElseThrow();
        boolean raw = !declaring.getTypeParameters().isEmpty()
                && context.asSupertype(component.asType(), declaring)
                        .map(supertype -> supertype.getTypeArguments().isEmpty())
                        .orElse(false);
        if (TypeNames.containsTypeVariable(resolved) || (raw && TypeNames.containsTypeVariable(declared))) {
            errors.report(
                    member,
                    "The type " + declared + " of " + describe(member) + " has a type variable the"
                            + " component does not resolve: give " + declaring.getSimpleName() + " a type argument");
            return;
        }
        var packageName = packageName(component);
        var inaccessible = new LinkedHashSet<String>();
        TypeNames.forEachDeclared(resolved, type -> {
            if (!MoreElements.isAccessible(type, packageName)) {
                inaccessible.add(type.getQualifiedName().toString());
            }
        });
        inaccessible.forEach(type -> errors.report(
                member,
                "The type " + type + " of " + describe(member) + " is not accessible from package " + packageName
                        + ", where the generated classes are"));
    }

    private Column column(TypeMirror type, boolean handle) {
        var kind = ColumnKind.of(type);
        if (kind != ColumnKind.REFERENCE) {
            var name = TypeNames.name(type);
            return new Column(kind, name, name, false);
        }
        var creation = TypeNames.wildcardForm(type, types);
        boolean view = !handle && !TypeNames.isReifiable(type);
        return new Column(kind, view ? TypeNames.name(type) : creation, creation, view);
    }

    // Whether a member is marked @EntityRef, and valid as one. The reference step reports a misplaced @EntityRef of
    // this compilation on the element itself; one inherited from a class file is reported here, on the component.
    private boolean entityRef(Element member, Errors errors) {
        if (!MoreElements.isAnnotatedWith(member, Names.ENTITY_REF)) {
            return false;
        }
        var problem = ReferenceStep.problem(member);
        if (problem == null) {
            return true;
        }
        errors.reportUnlessFromSource(member, problem);
        return false;
    }

    // The relationship a @Relation component is: a class, with exactly one @EntityRef member, a field, its target.
    private @Nullable Relation relation(TypeElement component, List<Member> members, Errors errors) {
        var annotation = context.annotation(component, Names.RELATION);
        if (annotation.isEmpty()) {
            return null;
        }
        var references = members.stream().filter(Member::entityRef).toList();
        var problem = relationProblem(component, references);
        if (problem != null) {
            // An accessor target is reported on its getter; the other problems are the component's.
            var target = references.size() == 1 ? references.getFirst() : null;
            errors.report(
                    target instanceof AccessorMember && component.getKind() != ElementKind.INTERFACE
                            ? target.element()
                            : component,
                    problem);
            return null;
        }
        return new Relation(references.getFirst().index(), annotation.get().enumConstant("onTargetDestroyed"));
    }

    private static @Nullable String relationProblem(TypeElement component, List<Member> references) {
        var name = component.getSimpleName();
        String problem = null;
        if (component.getKind() == ElementKind.INTERFACE) {
            problem = "A relationship's target is a long field, which the runtime writes, so a relationship is a"
                    + " class, and " + name + " is an interface";
        } else if (references.isEmpty()) {
            problem = "The relationship " + name + " has no @EntityRef member: mark its target, a long field, with"
                    + " @EntityRef";
        } else if (references.size() > 1) {
            problem = "The relationship " + name + " has " + references.size() + " @EntityRef members, "
                    + references.stream().map(Member::name).collect(Collectors.joining(", "))
                    + ", and a relationship has one target: keep @EntityRef on the target, and move the other"
                    + " references to another component";
        } else if (references.getFirst() instanceof AccessorMember target) {
            problem = "The target of the relationship " + name + ", " + target.name() + ", is an accessor pair, and a"
                    + " target is a long field, which the runtime writes alone: make " + target.name() + " a field";
        }
        return problem;
    }

    // The columns a serialized component writes to snapshots: every member but a transient field, each of a kind the
    // format holds (a primitive, String, an enum, or an @EntityRef long); any other is reported on its member.
    private List<SerializedColumn> serializedColumns(
            TypeElement component, List<Member> members, @Nullable Relation relation, Errors errors) {
        var name = component.getSimpleName();
        var columns = new ArrayList<SerializedColumn>();
        for (var member : members) {
            boolean target = relation != null && relation.target() == member.index();
            if (member instanceof FieldMember field
                    && field.field().getModifiers().contains(Modifier.TRANSIENT)) {
                if (target) {
                    errors.report(
                            member.element(),
                            name + "." + member.name()
                                    + ": the target of a relationship is serialized: remove transient");
                }
                continue;
            }
            var kind = serialKind(member);
            if (kind != null) {
                columns.add(new SerializedColumn(member, kind, kind.equals("ENUM") ? enumType(member) : null));
            } else if (member instanceof FieldMember) {
                errors.report(
                        member.element(),
                        name + "." + member.name() + ": field of type " + TypeNames.layoutName(member.type())
                                + " cannot be serialized;"
                                + " mark it transient or the component @Component(serialized = false)");
            } else {
                errors.report(
                        member.element(),
                        name + "." + member.name() + ": accessor pair of type " + TypeNames.layoutName(member.type())
                                + " cannot be"
                                + " serialized; make the component @Component(serialized = false), or keep the value"
                                + " in a transient field of a class component");
            }
        }
        return List.copyOf(columns);
    }

    // The FieldKind of a member: its primitive's, STRING, ENUM or ENTITY_REF, or null for any other type.
    private static @Nullable String serialKind(Member member) {
        if (member.entityRef()) {
            return "ENTITY_REF";
        }
        var type = member.type();
        if (type.getKind().isPrimitive()) {
            return type.getKind().name();
        }
        String kind = null;
        if (type.getKind() == TypeKind.DECLARED) {
            var element = (TypeElement) ((DeclaredType) type).asElement();
            if (element.getKind() == ElementKind.ENUM) {
                kind = "ENUM";
            } else if (element.getQualifiedName().contentEquals("java.lang.String")) {
                kind = "STRING";
            }
        }
        return kind;
    }

    private String enumType(Member member) {
        return elements.getBinaryName((TypeElement) ((DeclaredType) member.type()).asElement())
                .toString();
    }

    private void checkMembers(TypeElement component, List<Member> members, Errors errors) {
        var names = new HashSet<String>();
        members.stream()
                .filter(member -> !names.add(member.name()))
                .forEach(member -> errors.report(
                        member.element(),
                        "Two stored members of " + component.getSimpleName() + " are named " + member.name()
                                + ": rename one"));
    }

    private List<CodeBlock> constructorArguments(TypeElement component, Errors errors) {
        if (component.getKind() == ElementKind.INTERFACE) {
            return List.of();
        }
        var candidates = ElementFilter.constructorsIn(component.getEnclosedElements()).stream()
                .filter(constructor -> !constructor.getModifiers().contains(Modifier.PRIVATE))
                .toList();
        var chosen = candidates.stream()
                .filter(constructor -> constructor.getParameters().isEmpty())
                .findFirst()
                .orElse(candidates.size() == 1 ? candidates.getFirst() : null);
        if (chosen == null) {
            errors.report(
                    component,
                    candidates.isEmpty()
                            ? "A component needs a constructor that is not private, for $" + component.getSimpleName()
                                    + "$$Impl to call"
                            : "A component with several constructors that are not private needs one"
                                    + " without parameters");
            return List.of();
        }
        if (chosen.getThrownTypes().stream().anyMatch(this::isChecked)) {
            errors.report(chosen, "The constructor of a component cannot declare checked exceptions");
        }
        chosen.getParameters().forEach(parameter -> checkParameterType(component, parameter, errors));
        return chosen.getParameters().stream()
                .map(parameter -> zeroValue(parameter.asType()))
                .toList();
    }

    // $C$$Impl passes each parameter a null cast to the parameter's type, so it must be able to name that type.
    private static void checkParameterType(TypeElement component, VariableElement parameter, Errors errors) {
        var type = parameter.asType();
        var impl = "$" + component.getSimpleName() + "$$Impl";
        var advice = ": add a non-private no-argument constructor";
        if (TypeNames.containsTypeVariable(type)) {
            errors.report(
                    parameter,
                    "The type " + type + " of the constructor parameter " + parameter.getSimpleName()
                            + " has a type variable, which " + impl + " cannot name" + advice);
            return;
        }
        var packageName = packageName(component);
        var inaccessible = new LinkedHashSet<String>();
        TypeNames.forEachDeclared(type, declared -> {
            if (!MoreElements.isAccessible(declared, packageName)) {
                inaccessible.add(declared.getQualifiedName().toString());
            }
        });
        inaccessible.forEach(name -> errors.report(
                parameter,
                "The type " + name + " of the constructor parameter " + parameter.getSimpleName()
                        + " is not accessible from package " + packageName + ", where " + impl + " is" + advice));
    }

    private static CodeBlock zeroValue(TypeMirror type) {
        return switch (type.getKind()) {
            case BOOLEAN -> CodeBlock.of("false");
            case BYTE -> CodeBlock.of("(byte) 0");
            case SHORT -> CodeBlock.of("(short) 0");
            case CHAR -> CodeBlock.of("(char) 0");
            case INT -> CodeBlock.of("0");
            case LONG -> CodeBlock.of("0L");
            case FLOAT -> CodeBlock.of("0f");
            case DOUBLE -> CodeBlock.of("0d");
            default -> CodeBlock.of("($T) null", TypeNames.name(type));
        };
    }

    private boolean isChecked(TypeMirror type) {
        return !context.isSubtype(type, RuntimeException.class) && !context.isSubtype(type, Error.class);
    }

    // Whether generated code reaches a member by name, through `this` or a C-typed value. A public member counts even
    // when its declaring class cannot be named (a package-private class of another package): it is accessed as a
    // member of the component, which its own package can name.
    private static boolean isReachable(Element member, String packageName) {
        return member.getModifiers().contains(Modifier.PUBLIC) || MoreElements.isAccessible(member, packageName);
    }

    private boolean sameModule(TypeElement declaring, TypeElement component) {
        return elements.getModuleOf(declaring).equals(elements.getModuleOf(component));
    }

    private static String packageName(TypeElement component) {
        return MoreElements.packageOf(component).getQualifiedName().toString();
    }

    private static String describe(Element member) {
        return MoreElements.enclosingType(member)
                        .map(type -> type.getSimpleName() + ".")
                        .orElse("")
                + member;
    }

    // The length of a string in the modified UTF-8 of class files.
    private static long constantLength(String text) {
        // Standard UTF-8, except that NUL takes two bytes and a supplementary character six, as its two surrogates.
        return text.getBytes(StandardCharsets.UTF_8).length
                + text.chars().filter(c -> c == 0).count()
                + 2
                        * text.codePoints()
                                .filter(Character::isSupplementaryCodePoint)
                                .count();
    }

    /// An abstract getter and its setter, before they get a place in the layout.
    private record Pair(ExecutableElement getter, ExecutableElement setter, TypeMirror type) {}

    /// Reports the errors of a component, on the member they are about when it comes from this compilation, else on
    /// the component, and counts them.
    private final class Errors {

        private final TypeElement component;
        private int count;

        Errors(TypeElement component) {
            this.component = component;
        }

        void report(Element element, String message) {
            count++;
            if (context.isFromSource(element)) {
                diagnostics.on(element).error(message);
            } else {
                diagnostics.on(component).error(message);
            }
        }

        // For a problem another step reports on an element of this compilation: counted, and reported on the
        // component only when the element comes from a class file.
        void reportUnlessFromSource(Element element, String message) {
            count++;
            if (!context.isFromSource(element)) {
                diagnostics.on(component).error(message);
            }
        }
    }
}
