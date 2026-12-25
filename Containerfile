# Build environment only: the source is mounted at run time, see build.sh.
FROM docker.io/library/eclipse-temurin:17-jdk

ARG CMDLINE_TOOLS_VERSION=11076708
ARG CMDLINE_TOOLS_SHA256=2d2d50857e4eb553af5a6dc3ad507a17adf43d115264b1afc116f95c92e5e258

ENV ANDROID_HOME=/opt/android-sdk
# Both live in the cache volume. ANDROID_USER_HOME holds the debug signing key,
# which must survive container runs or debug updates would not install.
ENV GRADLE_USER_HOME=/cache/gradle
ENV ANDROID_USER_HOME=/cache/android

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl unzip \
    && rm -rf /var/lib/apt/lists/*

RUN curl -fsSL -o /tmp/tools.zip \
        "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_VERSION}_latest.zip" \
    && echo "${CMDLINE_TOOLS_SHA256}  /tmp/tools.zip" | sha256sum -c - \
    && mkdir -p "$ANDROID_HOME/cmdline-tools" \
    && unzip -q /tmp/tools.zip -d "$ANDROID_HOME/cmdline-tools" \
    && mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest" \
    && rm /tmp/tools.zip

# Accepts the Android SDK licences.
RUN export ANDROID_USER_HOME=/tmp/android \
    && mkdir -p "$ANDROID_USER_HOME" \
    && SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" \
    && yes | "$SDKMANAGER" --licenses > /dev/null \
    && "$SDKMANAGER" "platform-tools" "platforms;android-35" "build-tools;34.0.0" \
    && rm -rf "$ANDROID_USER_HOME"

WORKDIR /project
