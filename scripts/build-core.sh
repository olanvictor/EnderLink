#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
: "${NDK:?Defina ANDROID_NDK_HOME}"
BIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
UP=$(mktemp -d); trap 'rm -rf "$UP"' EXIT
# Reviewed upstream post-v0.2.1 commit: Pion SCTP and transport patch updates; no packet template changes.
SHA=c8173c9c91a552dd12f46f7f377fb44b7a651294
git -C "$UP" init -q
git -C "$UP" fetch --depth 1 https://github.com/FlowLabsWorks/NetherNetProxy.git "$SHA"
git -C "$UP" checkout -q --detach FETCH_HEAD
[[ $(git -C "$UP" rev-parse HEAD) == "$SHA" ]]
cd "$UP"
python3 - <<'PY'
from pathlib import Path

p = Path("cmd/nethernet-proxy/icelite.go")
s = p.read_text()

needle = 'func localCandidates(port int, ufrag string) ([]string, error) {'

replacement = needle + '''
    if raw := os.Getenv("ENDERLINK_LOCAL_IP"); raw != "" {
        ip := net.ParseIP(raw).To4()
        if ip == nil || !ip.IsGlobalUnicast() {
            return nil, fmt.Errorf("invalid EnderLink IPv4: %s", raw)
        }
        priority := (126 << 24) | (65535 << 8) | 255
        return []string{fmt.Sprintf(
            "a=candidate:1 1 udp %d %s %d typ host generation 0 ufrag %s network-id 0 network-cost 0",
            priority, ip, port, ufrag,
        )}, nil
    }
'''

assert s.count(needle) == 1
p.write_text(s.replace(needle, replacement, 1))

Path("cmd/nethernet-proxy/enderlink_test.go").write_text("""
package main

import (
    "strings"
    "testing"
)

func TestEnderLinkAndroidCandidate(t *testing.T) {
    t.Setenv("ENDERLINK_LOCAL_IP", "192.168.3.9")
    candidates, err := localCandidates(50000, "test")
    if err != nil || len(candidates) != 1 {
        t.Fatalf("candidate failure: %v %v", candidates, err)
    }
    if !strings.Contains(candidates[0], "192.168.3.9 50000") {
        t.Fatal(candidates)
    }
}

func TestEnderLinkInvalidIP(t *testing.T) {
    t.Setenv("ENDERLINK_LOCAL_IP", "invalid")
    if _, err := localCandidates(50000, "test"); err == nil {
        t.Fatal("invalid IP accepted")
    }
}
""")

# Allow slow clients more time to initialise the transfer world.
p = Path("cmd/nethernet-proxy/bedrock.go")
s = p.read_text()
old = "sessionTimeout       = 45 * time.Second"
assert s.count(old) == 1
p.write_text(s.replace(old, "sessionTimeout       = 90 * time.Second", 1))

print("EnderLink Android ICE patch applied")
PY
gofmt -w cmd/nethernet-proxy/icelite.go cmd/nethernet-proxy/enderlink_test.go

go test ./...
for spec in 'arm64-v8a arm64 aarch64-linux-android26-clang' 'armeabi-v7a arm armv7a-linux-androideabi26-clang'; do
  read -r abi arch cc <<< "$spec"
  out="$ROOT/app/src/main/jniLibs/$abi"; mkdir -p "$out"
  GOOS=android GOARCH="$arch" GOARM=7 CGO_ENABLED=1 CC="$BIN/$cc" go build -trimpath -buildmode=pie -o "$out/libendernet.so" ./cmd/nethernet-proxy
done
mkdir -p "$ROOT/app/src/main/assets/upstream"
cp LICENSE "$ROOT/app/src/main/assets/upstream/NetherNetProxy-LICENSE.txt"
# Use the actual module versions and license files linked in this build.
assets="$ROOT/app/src/main/assets/upstream"
go list -m all > "$assets/dependencies.txt"
cp "$(go env GOROOT)/LICENSE" "$assets/Go-LICENSE.txt"
go list -deps -f '{{if .Module}}{{if not .Module.Main}}{{.Module.Path}} {{.Module.Version}} {{.Module.Dir}}{{end}}{{end}}' ./cmd/nethernet-proxy | sed '/^$/d' | sort -u > "$UP/linked-modules.txt"
test -s "$UP/linked-modules.txt"
while read -r module version dir; do
  license=
  for file in LICENSE LICENSE.txt LICENSE.md; do
    if [[ -f "$dir/$file" ]]; then license="$dir/$file"; break; fi
  done
  test -n "$license" || { echo "Missing license for $module $version" >&2; exit 1; }
  printf '%s %s\n\n' "$module" "$version"
  cat "$license"
  printf '\n\n'
done < "$UP/linked-modules.txt" > "$assets/THIRD_PARTY_NOTICES.txt"
