#!/usr/bin/env sh
# Starts Kotahub against the Hub running on this machine instead of production.
# Override the target with: KOTAHUB_HUB_BASE_URL=http://host:port ./run-local.sh
# Pick a runtime with:      JAVA_HOME=/path/to/jdk-25 ./run-local.sh
set -eu
cd "$(dirname "$0")"

BASE_URL="${KOTAHUB_HUB_BASE_URL:-http://127.0.0.1:8081}"

# This project targets Java 25. A machine often has an older default `java`, which cannot load the
# classes at all (UnsupportedClassVersionError), so look for a 25 runtime before falling back.
if [ -z "${JAVA_HOME:-}" ]; then
    for candidate in \
        "$HOME/.jdk/25/usr/lib/jvm/java-25-openjdk-amd64" \
        "$HOME/.jdks/temurin-25" \
        /usr/lib/jvm/java-25-openjdk-amd64; do
        if [ -x "$candidate/bin/java" ]; then
            JAVA_HOME="$candidate"
            break
        fi
    done
fi

if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    JAVA="$JAVA_HOME/bin/java"
else
    JAVA=java
fi

echo "Kotahub -> $BASE_URL"
exec "$JAVA" -Dkotahub.hub.baseUrl="$BASE_URL" -jar target/kotahub-1.0.0.jar "$@"
