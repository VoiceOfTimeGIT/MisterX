#!/usr/bin/env bash
# Run the client test in an isolated project so the test entrypoint cannot ship.
set -euo pipefail
cd "$(dirname "$0")/.."
project=$(mktemp -d)
echo "Test workspace: $project"
cp -r src gradle gradlew settings.gradle build.gradle gradle.properties "$project/"
cp tools/PlayTest.java "$project/src/client/java/io/github/voiceoftimegit/misterx/"
cd "$project"
python3 - <<'PY'
from pathlib import Path
import json
path = Path("src/main/resources/fabric.mod.json")
data = json.loads(path.read_text())
data["entrypoints"]["fabric-client-gametest"] = ["io.github.voiceoftimegit.misterx.PlayTest"]
path.write_text(json.dumps(data))
PY
echo 'loom.runs.client.vmArg("-Dfabric.client.gametest")' >> build.gradle
if [[ -z "${DISPLAY:-}" && -z "${WAYLAND_DISPLAY:-}" ]]; then
    mkdir -p run
    echo 'preferredGraphicsBackend:"opengl"' > run/options.txt
    export SDL_VIDEO_DRIVER=offscreen SDL_VIDEODRIVER=offscreen LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null
fi
./gradlew runClient "$@" | tee story.log
grep -q 'STORY_OK sleep ending' story.log
