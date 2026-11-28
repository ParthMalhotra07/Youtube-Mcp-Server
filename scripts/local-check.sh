#!/usr/bin/env bash
set -u -o pipefail

cd "$(dirname "$0")/.." || exit 1
logs=$(mktemp -d "${TMPDIR:-/tmp}/youtube-mcp-local-check.XXXXXX") || exit 1
server_pid=""

cleanup() {
  if [[ -n "$server_pid" ]]; then
    kill "$server_pid" 2>/dev/null || true
    wait "$server_pid" 2>/dev/null || true
  fi
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

export YOUTUBE_API_KEY=test

if bash ./mvnw -B -ntp clean package -DskipTests >"$logs/build.log" 2>&1; then
  echo "PASS: Maven package"
else
  echo "FAIL: Maven package (see $logs/build.log)"
  echo "SKIP: automated tests, server startup, and read-only fetch"
  exit 1
fi

result=0
if bash ./mvnw -B -ntp test >"$logs/tests.log" 2>&1; then
  echo "PASS: automated tests"
else
  echo "FAIL: automated tests (see $logs/tests.log)"
  result=1
fi

jars=(target/*.jar)
if [[ ${#jars[@]} -ne 1 || ! -f "${jars[0]}" ]]; then
  echo "FAIL: expected one packaged server JAR under target/"
  echo "SKIP: read-only fetch"
  exit 1
fi
java -jar "${jars[0]}" --spring.profiles.active=default --server.address=127.0.0.1 --server.port=0 \
  >"$logs/server.log" 2>&1 &
server_pid=$!

port=""
for ((attempt = 0; attempt < 45; attempt++)); do
  if ! kill -0 "$server_pid" 2>/dev/null; then
    break
  fi
  if grep -q 'Started YoutubeMcpApplication' "$logs/server.log"; then
    port=$(sed -nE 's/.*Tomcat started on port ([0-9]+).*/\1/p' "$logs/server.log" | tail -n 1)
    if [[ -n "$port" ]]; then
      break
    fi
  fi
  sleep 1
done
if [[ -z "$port" ]]; then
  echo "FAIL: server startup (see $logs/server.log)"
  echo "SKIP: read-only fetch"
  exit 1
fi
echo "PASS: server startup on loopback port $port"

if curl -fsS --max-time 5 "http://127.0.0.1:$port/actuator/health" >"$logs/health.json" &&
   python3 -c 'import json, sys; sys.exit(json.load(sys.stdin).get("status") != "UP")' <"$logs/health.json"; then
  echo "PASS: read-only actuator health fetch returned UP"
else
  echo "FAIL: read-only actuator health fetch (see $logs/health.json)"
  result=1
fi

echo "Logs: $logs"
exit "$result"
