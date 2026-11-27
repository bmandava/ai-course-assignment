#!/bin/sh
# Compiles and runs the tests. Downloads the JUnit console jar on first run.
set -eu
cd "$(dirname "$0")"
VERSION=1.11.4
JAR=lib/junit-platform-console-standalone-$VERSION.jar
if [ ! -f "$JAR" ]; then
  mkdir -p lib
  curl -fsSL -o "$JAR" "https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/$VERSION/junit-platform-console-standalone-$VERSION.jar"
fi
rm -rf out
javac --release 21 -d out/main src/main/java/waitlist/*.java
javac --release 21 -cp "out/main:$JAR" -d out/test src/test/java/waitlist/*.java
java -jar "$JAR" execute --class-path out/main:out/test --scan-class-path --disable-banner
