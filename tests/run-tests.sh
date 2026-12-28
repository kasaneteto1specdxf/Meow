#!/bin/sh
# Нужен только JDK 8+, без Gradle и Minecraft.
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
P=src/main/java/com/example/auratrainer
javac -encoding UTF-8 -d "$OUT" $P/CpsScheduler.java $P/RotationGate.java $P/TargetSwitcher.java \
    $P/AttackStats.java $P/FriendNames.java $P/FinalSwingQueue.java tests/LogicTests.java
java -cp "$OUT" com.example.auratrainer.LogicTests "$@"
