#!/usr/bin/env bash
set -euo pipefail
project="$(cd "$(dirname "$0")/.." && pwd)"
classes="$(mktemp -d)"
trap 'rm -rf "$classes"' EXIT
if command -v javac >/dev/null; then compiler=(javac); else compiler=(java -m jdk.compiler/com.sun.tools.javac.Main); fi
src="$project/src/com/aurora/launcher"
"${compiler[@]}" -source 8 -target 8 -encoding UTF-8 -d "$classes" \
 "$src"/{JarvisLocalBrain,JarvisStudyData,JarvisStudyMore,JarvisLearningCatalog,JarvisDeviceIntent,JarvisResearchIntent,JarvisSpokenMath,JarvisDialogue,JarvisAnswer,JarvisStudyProfile,JarvisPassage,PortalPhysics,FlowMath,SpectrumRoles,SpotlightMath,WorkspacePacking,CornerCurve,OpticsMath,GlassTuning,JarvisQwenModel,JarvisCloudModel,VoiceCommandText,BatteryState,StackMath}.java \
 "$project/tests/SpectrumTest.java" "$project/tests/FlowMathTest.java" "$project/tests/OpticsMathTest.java" "$project/tests/GlassTuningTest.java" "$project/tests/WorkspacePackingTest.java" "$project/tests/CornerCurveTest.java" "$project/tests/PortalPhysicsTest.java" "$project/tests/JarvisProfileTest.java" "$project/tests/JarvisSimulation.java" "$project/tests/JarvisDialogueTest.java" "$project/tests/JarvisSmartTest.java" "$project/tests/JarvisLocalBrainTest.java" "$project/tests/JarvisQwenModelTest.java" "$project/tests/JarvisCloudModelTest.java" "$project/tests/VoiceCommandTest.java" "$project/tests/WidgetLogicTest.java"
java -cp "$classes" com.aurora.launcher.JarvisLocalBrainTest
java -cp "$classes" com.aurora.launcher.JarvisSmartTest
java -cp "$classes" com.aurora.launcher.JarvisDialogueTest
java -cp "$classes" com.aurora.launcher.JarvisSimulation
java -cp "$classes" com.aurora.launcher.JarvisProfileTest
java -cp "$classes" com.aurora.launcher.PortalPhysicsTest

java -cp "$classes" com.aurora.launcher.WorkspacePackingTest
java -cp "$classes" com.aurora.launcher.CornerCurveTest

java -cp "$classes" com.aurora.launcher.OpticsMathTest

java -cp "$classes" com.aurora.launcher.GlassTuningTest

java -cp "$classes" com.aurora.launcher.FlowMathTest

java -cp "$classes" com.aurora.launcher.SpectrumTest

java -cp "$classes" com.aurora.launcher.JarvisQwenModelTest
java -cp "$classes" com.aurora.launcher.VoiceCommandTest
java -cp "$classes" com.aurora.launcher.WidgetLogicTest

java -cp "$classes" com.aurora.launcher.JarvisCloudModelTest
