#!/bin/sh
# Builds and starts the CLI. Optional argument: capacity (default 2).
set -eu
cd "$(dirname "$0")"
javac --release 21 -d out/main src/main/java/waitlist/*.java
exec java -cp out/main waitlist.Main "$@"
