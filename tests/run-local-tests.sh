#!/usr/bin/env bash
set -euo pipefail
project="$(cd "$(dirname "$0")/.." && pwd)"
classes="$(mktemp -d)"
trap 'rm -rf "$classes"' EXIT
if command -v javac >/dev/null; then compiler=(javac); else compiler=(java -m jdk.compiler/com.sun.tools.javac.Main); fi
"${compiler[@]}" -source 8 -target 8 -encoding UTF-8 -d "$classes" "$project/src/com/aurora/launcher/JarvisLocalBrain.java" "$project/tests/JarvisLocalBrainTest.java"
java -cp "$classes" com.aurora.launcher.JarvisLocalBrainTest
