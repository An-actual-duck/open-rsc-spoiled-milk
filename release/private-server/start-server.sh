#!/bin/sh
set -eu
cd "$(dirname "$0")"
if ! command -v java >/dev/null 2>&1; then
  echo "Install Java 17 or newer, then start the server again." >&2
  exit 1
fi
save_dir=inc/sqlite
if [ ! -f "$save_dir/private_world.db" ]; then
  scratch=$(mktemp "$save_dir/.new-world.XXXXXX")
  trap 'rm -f "$scratch"' EXIT
  cp "$save_dir/myworld_seed.db" "$scratch"
  mv -n "$scratch" "$save_dir/private_world.db"
  rm -f "$scratch"
  trap - EXIT
fi
exec java @server.args -cp 'lib/*:core-gameplay-overlay.jar:core.jar' com.openrsc.server.Server myworld.conf
