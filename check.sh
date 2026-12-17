#!/usr/bin/env bash
set -eu -o pipefail
cd "$(dirname "$0")"
tmp="$(mktemp -d)"
trap 'rm -rf -- "$tmp"' EXIT
src=app/src/main/java/dev/harbour/client
java --module jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:all,-options -Werror -d "$tmp" \
    "$src/WebPolicy.java" checks/*.java
java -cp "$tmp" ParseSources "$src"/*.java
java -cp "$tmp" dev.harbour.client.PolicyTest
if grep -En 'ACTION_VIEW|ACTION_SEND|addJavascriptInterface|evaluateJavascript|requestFocusFromTouch|\.getCookie\(|\.setCookie\(|startActivity\(|[Bb]attery[Mm]anager|[Ww]ake[Ll]ock' "$src"/*.java; then
    echo "Unexpected external launch, page access or device monitoring found." >&2
    exit 1
fi
echo "Static checks passed"
