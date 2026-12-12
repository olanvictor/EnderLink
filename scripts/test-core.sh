#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
D=$(mktemp -d);trap 'rm -rf "$D"' EXIT
SRC=app/src/main/java/com/olan/enderlink
javac -d "$D" "$SRC"/{ServerSpec,RakNet,LegacyRelay,UpdateRules}.java app/src/test/java/com/olan/enderlink/CoreTests.java
java -cp "$D" com.olan.enderlink.CoreTests
