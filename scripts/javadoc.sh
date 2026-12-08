#!/usr/bin/env bash
#
# Builds the API documentation of the published modules of an ecs checkout as
# one site, the way the JDK documentation is built: a single javadoc run over
# all modules, so that the site has one module index, one search over every
# module, and links from one module to another and to the JDK.
#
# The modules are ecs and ecs-testing, the published modules that export an
# API. ecs-processor exports no package: it is used through javac, not as an
# API.
#
# It works on the sources of any tag, so that older versions can be documented
# with the script of today.
#
# Usage:  scripts/javadoc.sh <checkout> <output directory>
#         scripts/javadoc.sh . target/apidocs

set -euo pipefail

# The JDK whose API the documentation links to: the release ecs compiles for.
JDK=25
# The element-list of its documentation, committed beside this script, so that
# building the documentation does not depend on docs.oracle.com being reachable:
# with -Werror, javadoc fails when it cannot fetch it. Copied from
# https://docs.oracle.com/en/java/javase/25/docs/api/element-list; the links
# still go to docs.oracle.com.
JDK_ELEMENT_LIST_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/jdk-$JDK
MODULE_DIRS=(ecs ecs-testing)

die() {
    printf 'error: %s\n' "$*" >&2
    exit 1
}

[[ $# -eq 2 ]] || die "Usage: $0 <checkout> <output directory>"
checkout=$(cd "$1" && pwd)
output=$2
[[ -f $checkout/pom.xml && -x $checkout/mvnw ]] || die "$checkout is not an ecs checkout."
# The project's version is the first <version> after the parent's.
version=$(awk '/<\/parent>/ { found = 1 } found && /<version>/ { gsub(/.*<version>|<\/version>.*/, ""); print; exit }' \
    "$checkout/pom.xml")
[[ -n $version ]] || die "No version in $checkout/pom.xml."
[[ -f $JDK_ELEMENT_LIST_DIR/element-list ]] || die "No $JDK_ELEMENT_LIST_DIR/element-list."

# The third-party modules the ecs modules require, from each module's compile
# class path. The ecs modules themselves come from their sources: compiling
# lets the reactor resolve them without their version being in a repository,
# and runs the annotation processors whose output the sources refer to.
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
(cd "$checkout" && ./mvnw -B -q --no-transfer-progress -DskipTests \
    -pl "$(IFS=,; echo "${MODULE_DIRS[*]}")" -am compile \
    dependency:build-classpath -DincludeScope=compile \
    -Dmdep.outputFile="$work/classpath-\${project.artifactId}.txt")
# The files end without a newline: awk adds it, so that the last entry of one
# file and the first of the next stay apart.
module_path=$(awk 1 "$work"/classpath-*.txt | tr ':' '\n' \
    | grep -v -e '^$' -e '/be/imgn/ecs/' -e '/target/classes' | sort -u | paste -sd: -)

# Each module's source roots: src/main/java, the processors' output, and any
# other root the build adds, such as the padding classes of ecs.
modules=()
source_paths=()
for dir in "${MODULE_DIRS[@]}"; do
    descriptor=$checkout/$dir/src/main/java/module-info.java
    [[ -f $descriptor ]] || die "No $descriptor."
    # The module name follows the keyword, after an optional "open".
    name=$(grep -m 1 -oE '^(open[[:space:]]+)?module[[:space:]]+[A-Za-z0-9_.]+' "$descriptor" | awk '{print $NF}')
    [[ -n $name ]] || die "No module declaration in $descriptor."
    roots=$checkout/$dir/src/main/java
    for extra in "$checkout/$dir/src/padded/java" "$checkout/$dir/target/generated-sources/annotations"; do
        [[ -d $extra ]] && roots+=:$extra
    done
    modules+=("$name")
    source_paths+=(--module-source-path "$name=$roots")
done

rm -rf "$output"
# The same checks as the parent POM's javadoc configuration: -Werror for
# failOnWarnings, -Xdoclint:all,-missing for doclint.
javadoc -d "$output" -quiet -notimestamp -Werror -Xdoclint:all,-missing \
    --release "$JDK" \
    "${source_paths[@]}" \
    --module "$(IFS=,; echo "${modules[*]}")" \
    ${module_path:+--module-path "$module_path"} \
    -linkoffline "https://docs.oracle.com/en/java/javase/$JDK/docs/api/" "$JDK_ELEMENT_LIST_DIR" \
    -doctitle "ecs $version API" \
    -windowtitle "ecs $version API"

# A Markdown link that javadoc cannot parse, such as one whose signature has
# unescaped array brackets, is printed as its raw text, without a warning.
# Code is left out, as `a[i][j]` is valid there, and so are array types in the
# signatures javadoc prints outside code, such as `Enum[][]`.
broken=$(find "$output" -name "*.html" -exec perl -0777 -ne \
    's#<(code|pre)\b.*?</\1>##gs; print "$ARGV\n" if /(?<!\[)\]\[(?!\])|\[#/' {} +)
[[ -z $broken ]] || die "Raw Markdown links in the documentation, in:"$'\n'"$broken"
