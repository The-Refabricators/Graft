#!/usr/bin/env bash
# Boot the dev dedicated server, wait for Done, stop it, and check the log for mixin/data errors.
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT"

mkdir -p run build
printf 'eula=true\n' > run/eula.txt
cat > run/server.properties <<'SERVER_PROPERTIES'
online-mode=false
level-name=graft_smoke
level-type=minecraft\:flat
generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}]}
difficulty=peaceful
max-tick-time=-1
spawn-protection=0
server-port=25699
SERVER_PROPERTIES

rm -rf run/graft_smoke run/logs/latest.log build/server-smoke-gradle.log
FIFO=$(mktemp -u "${TMPDIR:-/tmp}/graft-smoke-in.XXXXXX")
mkfifo "$FIFO"
cleanup() {
  exec 3>&- 2>/dev/null || true
  rm -f "$FIFO"
}
trap cleanup EXIT

./gradlew runServer ${GRADLE_EXTRA_ARGS:-} --console=plain > build/server-smoke-gradle.log 2>&1 < "$FIFO" &
SERVER_PID=$!
exec 3>"$FIFO"

DEADLINE=$((SECONDS + 180))
STARTED=0
while [ "$SECONDS" -lt "$DEADLINE" ]; do
  if [ -f run/logs/latest.log ] && grep -q 'Done (' run/logs/latest.log && kill -0 "$SERVER_PID" 2>/dev/null; then
    STARTED=1
    break
  fi
  if ! kill -0 "$SERVER_PID" 2>/dev/null; then
    break
  fi
  sleep 1
done
if [ "$STARTED" != "1" ]; then
  echo "Graft server smoke did not reach Done; tail:" >&2
  tail -80 build/server-smoke-gradle.log >&2
  exit 1
fi

printf 'stop\n' >&3
exec 3>&-
wait "$SERVER_PID" || true

LOG=run/logs/latest.log
if grep -nE 'Mixin apply failed|@Mixin target .* was not found|Error loading class|Could not execute entrypoint|Failed to start the minecraft server|Failed to parse recipe|Couldn.t parse advancement|No data fixer registered|No key layers in MapLike' "$LOG" \
    | grep -v 'Error loading class: com/electronwill/nightconfig/core/io/IoUtils' | grep -q .; then
  echo "Graft server smoke found errors in $LOG" >&2
  exit 1
fi
if grep -nE '\[[^]]*/(ERROR|FATAL)\]' "$LOG" | grep -q .; then
  echo "Graft server smoke found ERROR/FATAL log lines in $LOG" >&2
  exit 1
fi
echo "Graft server smoke passed: reached Done, no mixin or data errors"
