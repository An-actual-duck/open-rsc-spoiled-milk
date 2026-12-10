# Hosting Docs

This folder holds current hosting documentation for Spoiled Milk.

- `private-server-setup-guide.md`: player-facing instructions for running a
  private local server from the repo.

Public hosted-alpha operation is handled by the guarded scripts in `scripts/`,
especially `scripts/run-hosted-server.sh`, `scripts/stop-hosted-server.sh`, and
`scripts/live-status.sh`. Use `scripts/deploy-live-main.sh` from the manager
checkout only after an explicitly authorized in-game `::update` warning has
completed and gracefully stopped the public server; release publication alone
is never shutdown permission. Deployment refuses to change tracked files
beneath a running JVM. Persistent live data belongs under
`~/.local/share/spoiled-milk/live`, outside Git worktrees.

## Downloadable private world

Extract the private-server ZIP, then follow `START-HERE.txt`. Each folder can
run independently. The host edits `server/connections.conf`. Players set the
destination in `client/game-files/Cache/ip.txt` and `port.txt`.

To build the bundle on Linux, download the official universal player ZIP for the
desired release and verify its checksum against that release's SHA256SUMS.txt.
Use a checkout with the corresponding Git tag, a JDK, and Python 3.12 or newer.

```sh
python3 scripts/package-private-server.py /path/to/spoiled-milk-client.zip
```

The builder compiles the tagged server and plugins, verifies the paired map,
and packages an empty SQLite world with the released desktop client. Its output
is `output/releases/<version>/spoiled-milk-private-server.zip`. Use `--output`
for a separate review build. Distribute the client and server together when
updating a private world.
