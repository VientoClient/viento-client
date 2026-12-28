#!/bin/bash
# Checks the Forge (SRG) jars against the game files a Viento data folder already has (every version in parallel).
# Usage: tools/refcheck.sh <data folder> [jar folder]      jars: <mc>-forge.jar
cd "$(dirname "$0")/.."
lib="$1/libraries"; hud="${2:-../src-tauri/resources/hud}"
java="$(ls -d "/c/Program Files/Eclipse Adoptium/"jdk-25* | head -1)/bin/java"
cp="$(cygpath -m "$(ls "$lib"/org/ow2/asm/asm/*/asm-9*.jar | sort -V | tail -1)");$(cygpath -m "$(ls "$lib"/org/ow2/asm/asm-tree/*/asm-tree-9*.jar | sort -V | tail -1)")"
check() {
    local v=$1 game
    game=$(ls "$lib"/net/minecraftforge/forge/$v-*/forge-$v-*-client.jar "$lib"/net/minecraft/client/$v-*/client-$v-*-srg.jar "$lib"/net/minecraftforge/forge/$v-*/forge-$v-*-universal.jar 2>/dev/null)
    [ -z "$game" ] && { echo "$v: not installed"; return; }
    echo "$v: $("$java" -Xmx300m -cp "$cp" tools/RefCheck.java "$hud/$v-forge.jar" $game 2>&1)"
}
for v in 1.16.5 1.17.1 1.18.1 1.18.2 1.19 1.19.2 1.19.3 1.19.4 1.20.1 1.20.2 1.20.4; do check $v & [ $(jobs -r | wc -l) -ge 4 ] && wait -n; done
wait
