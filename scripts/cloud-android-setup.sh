#!/usr/bin/env bash
set -eu

PROJECT_DIR=/workspace/APPLE-LUNCHER-18-PRO-MAX-LUNCHER
if [ -n "${TASK_PROJECT_DIR:-}" ]; then PROJECT_DIR="$TASK_PROJECT_DIR"; fi
TOOLS_ROOT=/tmp/ultimate-apple-launcher-toolchain
if [ -n "${TASK_TOOLS_ROOT:-}" ]; then TOOLS_ROOT="$TASK_TOOLS_ROOT"; fi
SDK_ROOT="$TOOLS_ROOT/android-sdk"
JDK_HOME="$TOOLS_ROOT/jdk-root/usr/lib/jvm/java-21-openjdk-amd64"
ANDROID_USER_HOME="$TOOLS_ROOT/android-user"
GRADLE_USER_HOME="$TOOLS_ROOT/gradle-home"
APT_ROOT="$TOOLS_ROOT/apt"
SDK_MANAGER="$SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"

mkdir -p "$TOOLS_ROOT" "$ANDROID_USER_HOME" "$GRADLE_USER_HOME"

if [ ! -x "$JDK_HOME/bin/javac" ]; then
    mkdir -p "$APT_ROOT/lists/partial" "$APT_ROOT/archives/partial"
    chmod -R a+rwx "$APT_ROOT"
    cat > "$APT_ROOT/debian.sources.list" <<'EOF'
deb [signed-by=/usr/share/keyrings/debian-archive-keyring.gpg] https://deb.debian.org/debian trixie main
deb [signed-by=/usr/share/keyrings/debian-archive-keyring.gpg] https://security.debian.org/debian-security trixie-security main
EOF
    apt_get() {
        apt-get \
            -o "Dir::Etc::sourcelist=$APT_ROOT/debian.sources.list" \
            -o Dir::Etc::sourceparts=- \
            -o "Dir::State::lists=$APT_ROOT/lists" \
            -o "Dir::Cache::archives=$APT_ROOT/archives" \
            "$@"
    }
    apt_get -o APT::Get::List-Cleanup=0 update
    (
        cd "$APT_ROOT/archives"
        apt_get download openjdk-21-jre-headless openjdk-21-jdk-headless
    )
    mkdir -p "$TOOLS_ROOT/jdk-root"
    for package in "$APT_ROOT"/archives/openjdk-21-*.deb; do
        dpkg-deb -x "$package" "$TOOLS_ROOT/jdk-root"
    done
fi

if [ ! -x "$SDK_MANAGER" ]; then
    mkdir -p "$SDK_ROOT/cmdline-tools" "$TOOLS_ROOT/cmdline-unpack"
    curl --fail --location --silent --show-error \
        --output "$TOOLS_ROOT/commandlinetools-linux.zip" \
        https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
    unzip -q "$TOOLS_ROOT/commandlinetools-linux.zip" -d "$TOOLS_ROOT/cmdline-unpack"
    rm -rf "$SDK_ROOT/cmdline-tools/latest"
    mv "$TOOLS_ROOT/cmdline-unpack/cmdline-tools" "$SDK_ROOT/cmdline-tools/latest"
fi

export JAVA_HOME="$JDK_HOME"
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_HOME="$SDK_ROOT"
export ANDROID_SDK_ROOT="$SDK_ROOT"
export ANDROID_USER_HOME
export GRADLE_USER_HOME

JAVA_NETWORK_OPTS=
if [ -n "${HTTPS_PROXY:-}" ]; then
    proxy_authority="${HTTPS_PROXY#*://}"
    proxy_authority="${proxy_authority%%/*}"
    proxy_authority="${proxy_authority##*@}"
    proxy_host="${proxy_authority%:*}"
    proxy_port="${proxy_authority##*:}"
    JAVA_NETWORK_OPTS="-Dhttps.proxyHost=$proxy_host -Dhttps.proxyPort=$proxy_port -Dhttp.proxyHost=$proxy_host -Dhttp.proxyPort=$proxy_port"
fi

if [ -n "${CODEX_PROXY_CERT:-}" ] && [ -r "$CODEX_PROXY_CERT" ]; then
    TRUST_STORE="$TOOLS_ROOT/java-truststore.p12"
    if [ ! -f "$TRUST_STORE" ]; then
        cp /etc/ssl/certs/java/cacerts "$TRUST_STORE"
        "$JAVA_HOME/bin/keytool" -importcert -noprompt \
            -alias codex-environment-proxy-ca \
            -file "$CODEX_PROXY_CERT" \
            -keystore "$TRUST_STORE" -storepass changeit >/dev/null
    fi
    JAVA_NETWORK_OPTS="$JAVA_NETWORK_OPTS -Djavax.net.ssl.trustStore=$TRUST_STORE -Djavax.net.ssl.trustStorePassword=changeit"
fi

if [ -n "$JAVA_NETWORK_OPTS" ]; then
    export JAVA_TOOL_OPTIONS="$JAVA_NETWORK_OPTS ${JAVA_TOOL_OPTIONS:-}"
fi

yes 2>/dev/null | "$SDK_MANAGER" --sdk_root="$SDK_ROOT" --licenses >/dev/null
"$SDK_MANAGER" --sdk_root="$SDK_ROOT" --install \
    'platform-tools' 'platforms;android-35' 'build-tools;35.0.0'

cd "$PROJECT_DIR"
./gradlew assembleDebug
