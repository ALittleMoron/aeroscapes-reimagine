#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.."

install_jdk() {
  local key="$1" java_home="$2" archive="$2.tar.gz"
  local pin java_url java_sha256
  pin="$(python3 - "$key" <<'PY'
import json
import sys

with open("toolchain.json", encoding="utf-8") as source:
    pin = json.load(source)["java"][sys.argv[1]]
print(pin["url"], pin["sha256"])
PY
)"
  read -r java_url java_sha256 <<< "$pin"
  curl --fail --silent --show-error --location --proto '=https' --proto-redir '=https' --retry 3 "$java_url" --output "$archive"
  printf '%s  %s\n' "$java_sha256" "$archive" | sha256sum --check
  mkdir -p "$java_home"
  tar -xzf "$archive" --strip-components=1 -C "$java_home"
}

corretto_home="$RUNNER_TEMP/corretto25"
zulu_home="$RUNNER_TEMP/zulu21"
install_jdk linux_x64_jdk "$corretto_home"
install_jdk linux_x64_jdk_21 "$zulu_home"
printf 'JAVA_HOME=%s\nJAVA_HOME_25_X64=%s\nJAVA_HOME_21_X64=%s\n' "$corretto_home" "$corretto_home" "$zulu_home" >> "$GITHUB_ENV"
printf '%s/bin\n' "$corretto_home" >> "$GITHUB_PATH"
