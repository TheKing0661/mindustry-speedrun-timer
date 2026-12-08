#!/bin/sh
# Usage: ./build.sh path/to/Mindustry.jar   (official v154+ desktop jar)
set -e
MINDUSTRY_JAR="${1:?usage: ./build.sh path/to/Mindustry.jar}"
cd "$(dirname "$0")"
rm -rf build
mkdir -p build/classes
javac --release 8 -cp "$MINDUSTRY_JAR" -d build/classes src/speedruntimer/*.java
cp mod.hjson build/classes/
cp -r bundles build/classes/
(cd build/classes && jar cf ../SpeedrunTimer.jar mod.hjson bundles speedruntimer/*.class)
echo "Built build/SpeedrunTimer.jar"
