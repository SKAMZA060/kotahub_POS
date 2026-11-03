#!/usr/bin/env sh
# Builds a native Kotahub installer for the machine this runs on.
#
#   ./package.sh            # Ubuntu/Debian -> dist/kotahub_1.0.0_amd64.deb
#                           # Windows        -> dist/kotahub_1.0.0_win64.msi
#
# A native installer cannot be cross-built: jpackage delegates to dpkg-deb on Linux and to the WiX
# toolset on Windows. Run this on each target OS (or in a matching CI runner); the artifact names it
# produces are the ones the Hub download page publishes.
set -eu
cd "$(dirname "$0")"

VERSION="${KOTAHUB_VERSION:-1.0.0}"
APP_NAME="kotahub"
VENDOR="MySpazaPOS"
DESCRIPTION="Kotahub kitchen point of sale"

# Java 25 is required to build and to run. Prefer a full JDK 25 over whatever `java` is on PATH.
if [ -z "${JAVA_HOME:-}" ]; then
    for candidate in \
        "$HOME/.jdks/temurin-25" \
        "/opt/jdk-25"* \
        "/usr/lib/jvm/java-25-openjdk-amd64" \
        "$HOME/.jdk/25/usr/lib/jvm/java-25-openjdk-amd64"; do
        if [ -x "$candidate/bin/jpackage" ]; then
            JAVA_HOME="$candidate"
            break
        fi
    done
fi
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/jpackage" ]; then
    JPACKAGE="$JAVA_HOME/bin/jpackage"
elif command -v jpackage >/dev/null 2>&1; then
    JPACKAGE=jpackage
else
    echo "jpackage not found. Install a JDK 25 (it ships jpackage) and set JAVA_HOME." >&2
    exit 1
fi

# Fall back to whatever `java`/`mvn` resolve to when no JAVA_HOME was found; setup-java in CI
# always sets one, so this only matters for a hand-run build.
export PATH="${JAVA_HOME:+$JAVA_HOME/bin:}$PATH"

echo "==> Building the shaded application jar"
mvn -B -q clean package

rm -rf build/stage dist
mkdir -p build/stage dist
# Resolve the shaded jar rather than assuming pom.xml's version equals $VERSION: CI passes the
# release version, which is deliberately decoupled from the artifact version.
JAR="$(find target -maxdepth 1 -name 'kotahub-*.jar' \
    ! -name 'original-*' ! -name '*-sources.jar' ! -name '*-javadoc.jar' | head -1)"
[ -n "$JAR" ] || { echo "No shaded jar in target/ - did mvn package run?" >&2; exit 1; }
JAR_NAME="$(basename "$JAR")"
echo "    using $JAR_NAME"
# Only the shaded jar: jpackage treats every jar in --input as part of the app.
cp "$JAR" build/stage/

case "$(uname -s)" in
    Linux)
        echo "==> Packaging .deb"
        ICON="packaging/kotahub.png"
        OUT_NAME="${APP_NAME}_${VERSION}_amd64.deb"
        "$JPACKAGE" \
            --type deb \
            --name "$APP_NAME" \
            --app-version "$VERSION" \
            --input build/stage \
            --main-jar "$JAR_NAME" \
            --main-class Main.Main \
            --icon "$ICON" \
            --dest dist \
            --vendor "$VENDOR" \
            --description "$DESCRIPTION" \
            --linux-shortcut \
            --linux-menu-group Office \
            --linux-app-category Office \
            --linux-package-name "$APP_NAME" \
            --about-url "https://myspazapos.co.za"
        ;;
    Darwin)
        echo "==> Packaging .dmg"
        OUT_NAME="${APP_NAME}_${VERSION}_macos.dmg"
        "$JPACKAGE" \
            --type dmg \
            --name "$APP_NAME" \
            --app-version "$VERSION" \
            --input build/stage \
            --main-jar "$JAR_NAME" \
            --main-class Main.Main \
            --icon packaging/kotahub.ico \
            --dest dist \
            --vendor "$VENDOR" \
            --description "$DESCRIPTION"
        ;;
    MINGW*|MSYS*|CYGWIN*|Windows_NT)
        echo "==> Packaging .msi (needs WiX Toolset 3.x on PATH)"
        OUT_NAME="${APP_NAME}_${VERSION}_win64.msi"
        "$JPACKAGE" \
            --type msi \
            --name "$APP_NAME" \
            --app-version "$VERSION" \
            --input build/stage \
            --main-jar "$JAR_NAME" \
            --main-class Main.Main \
            --icon packaging/kotahub.ico \
            --dest dist \
            --vendor "$VENDOR" \
            --description "$DESCRIPTION" \
            --win-shortcut \
            --win-menu \
            --win-dir-chooser \
            --win-per-user-install
        ;;
    *)
        echo "Unsupported OS: $(uname -s). Run this on Windows or Ubuntu/Debian." >&2
        exit 1
        ;;
esac

# jpackage names the artifact itself; the download page publishes a fixed name, so normalise it here
# rather than letting the page and the bucket disagree.
PRODUCED=$(find dist -maxdepth 1 -type f ! -name "$OUT_NAME" | head -1)
if [ -n "$PRODUCED" ] && [ ! -f "dist/$OUT_NAME" ]; then
    mv "$PRODUCED" "dist/$OUT_NAME"
fi

echo "==> Built: $(ls -lh "dist/$OUT_NAME" | awk '{print $9, "("$5")"}')"
echo "    Upload it to the Hub bucket with this exact filename so /download can serve it."
