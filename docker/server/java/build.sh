#!/usr/bin/env bash
# Builds the Java modules file (lib/modules) of a runtime whose startup cache can hold a whole server.
#   docker/server/java/build.sh <folder of jmods> <release file of the runtime> <new modules file>
# Run with the JDK of the very version the jmods and the runtime have.
set -euo pipefail
usage='usage: build.sh <folder of jmods> <release file> <new modules file>'
jmods=${1:?$usage}
release=${2:?$usage}
out=${3:?$usage}
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

version=$(sed -n 's/^JAVA_VERSION="\(.*\)"/\1/p' "$release")
modules=$(sed -n 's/^MODULES="\(.*\)"/\1/p' "$release" | tr ' ' ,)

jmod extract --dir "$work/base" "$jmods/java.base.jmod"
java "$here/PatchMethodTypes.java" "$work/base/classes"
javac --patch-module "java.base=$here" -d "$work/base/classes" "$here/ShardedMap.java"
mkdir "$work/jmods"
cp "$jmods"/*.jmod "$work/jmods/"
rm "$work/jmods/java.base.jmod"
sections=()
for section in classes:--class-path bin:--cmds conf:--config lib:--libs include:--header-files legal:--legal-notices man:--man-pages; do
  if [[ -d $work/base/${section%%:*} ]]; then sections+=("${section#*:}" "$work/base/${section%%:*}"); fi
done
jmod create --module-version "$version" --target-platform linux-amd64 "${sections[@]}" "$work/jmods/java.base.jmod"
jlink --strip-java-debug-attributes --module-path "$work/jmods" --add-modules "$modules" --output "$work/runtime"
cp "$work/runtime/lib/modules" "$out"
