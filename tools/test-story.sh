#!/usr/bin/env bash
# Run the client test in an isolated project so the test entrypoint cannot ship.
set -euo pipefail
cd "$(dirname "$0")/.."
project=$(mktemp -d)
echo "Test workspace: $project"
cp -r src gradle gradlew settings.gradle build.gradle gradle.properties "$project/"
test_class=${TEST_CLASS:-PlayTest}
cp "tools/$test_class.java" "$project/src/client/java/io/github/voiceoftimegit/misterx/"
cd "$project"
python3 - "$test_class" <<'PY'
from pathlib import Path
import json, sys
path = Path("src/main/resources/fabric.mod.json")
data = json.loads(path.read_text())
data["entrypoints"]["fabric-client-gametest"] = ["io.github.voiceoftimegit.misterx." + sys.argv[1]]
path.write_text(json.dumps(data))
PY
echo 'loom.runs.client.vmArg("-Dfabric.client.gametest")' >> build.gradle
if [[ "${NATURAL:-0}" = 1 ]]; then
    echo 'loom.runs.client.vmArg("-Dmisterx.natural=true")' >> build.gradle
fi
if [[ -z "${DISPLAY:-}" && -z "${WAYLAND_DISPLAY:-}" ]]; then
    mkdir -p run
    echo 'preferredGraphicsBackend:"opengl"' > run/options.txt
    export SDL_VIDEO_DRIVER=offscreen SDL_VIDEODRIVER=offscreen LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null
fi
./gradlew runClient "$@" | tee story.log
if [[ "$test_class" = CoopTest ]]; then
    grep -q "COOP_OK" story.log
elif [[ "$test_class" = HospitalTest || "$test_class" = FinaleTest || "$test_class" = FourthDayTest || "$test_class" = ThirdDayTest || "$test_class" = DayTwoTest || "$test_class" = ArchiveTest ]]; then
    grep -q "HOSPITAL_OK tour" story.log
else
    grep -q "STORY_OK sleep ending" story.log
fi
