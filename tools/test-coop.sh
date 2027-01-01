#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export TEST_CLASS=CoopTest
export COOP_DIR=$(mktemp -d)
export COOP_PORT=$(python3 -c 'import socket; s=socket.socket(); s.bind(("127.0.0.1",0)); print(s.getsockname()[1])')
echo "$COOP_DIR"
COOP_ROLE=host ./test-story.sh "$@" >"$COOP_DIR/host.log" 2>&1 &
host=$!
COOP_ROLE=guest ./test-story.sh "$@" >"$COOP_DIR/guest.log" 2>&1 &
guest=$!
status=0
wait "$host" || status=1
wait "$guest" || status=1
if ((status)); then exit 1; fi
test -f "$COOP_DIR/finished"
grep COOP_OK "$COOP_DIR"/*.log
