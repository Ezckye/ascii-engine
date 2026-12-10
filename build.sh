#!/usr/bin/env sh
# Compile the engine and package it as a library JAR. Needs JDK 17+.
set -e
cd "$(dirname "$0")"
rm -rf out && mkdir -p out dist
javac --release 17 -d out $(find src/main/java -name '*.java')
jar --create --file dist/ascii-engine.jar -C out .
echo "built dist/ascii-engine.jar"
