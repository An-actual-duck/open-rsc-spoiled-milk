#!/usr/bin/env sh
set -eu

SCRIPT_DIR=$(CDPATH= cd "$(dirname "$0")" && pwd)
ROOT_DIR=$(CDPATH= cd "$SCRIPT_DIR/../.." && pwd)

echo "Spoiled Milk local client"
echo "This points the repo client at the private development server."
echo

SERVER_PORT=$(
  sed -n 's/^[[:space:]]*server_port:[[:space:]]*\([0-9][0-9]*\).*/\1/p' \
    "$ROOT_DIR/server/myworld.conf" | head -n 1
)
if [ -z "$SERVER_PORT" ] || [ "$SERVER_PORT" -lt 1 ] || [ "$SERVER_PORT" -gt 65535 ] || [ "$SERVER_PORT" -eq 43605 ]; then
  echo "Set a valid private server_port in $ROOT_DIR/server/myworld.conf."
  exit 1
fi

MYWORLD_DEV_PORT="$SERVER_PORT" \
CLIENT_JVM_ARGS="-Dspoiledmilk.nativeHdInterface=true ${CLIENT_JVM_ARGS:-}" \
  exec "$ROOT_DIR/scripts/run-client.sh" --dev
