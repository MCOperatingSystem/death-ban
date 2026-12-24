#!/bin/bash
# Starts a real dedicated server with the mod for each given version and runs the in-game check in
# src/smoketest. Mods put in run/VERSION/mods are loaded too. Usage: ./smoketest.sh 26.3 1.21.11 ...
# Logs in build/smoketest/.
cd "$(dirname "$0")"
mkdir -p build/smoketest
status=0
port=${SMOKE_PORT:-25600}
for v in "$@"; do
  port=$((port + 1))
  dir=run/$v
  log=build/smoketest/$v.log
  rm -rf "$dir/world" "$dir/banned-players.json" "$dir/config"
  mkdir -p "$dir"
  echo "eula=true" > "$dir/eula.txt"
  cat > "$dir/server.properties" <<PROPS
online-mode=false
white-list=false
server-ip=127.0.0.1
server-port=$port
level-type=minecraft\:flat
difficulty=normal
view-distance=3
simulation-distance=3
spawn-protection=0
PROPS
  timeout ${SMOKE_TIMEOUT:-300} ./gradlew ":$v:runServer" -Psmoketest --no-parallel -q > "$log" 2>&1 < /dev/null
  if grep -q "\[smoke test\] OK" "$log"; then
    echo "PASS $v"
  else
    echo "FAIL $v ($log)"
    grep "\[smoke test\]" "$log"
    status=1
  fi
done
exit $status
