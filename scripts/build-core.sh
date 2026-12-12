#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
: "${NDK:?Defina ANDROID_NDK_HOME}"
BIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
UP=$(mktemp -d); trap 'rm -rf "$UP"' EXIT
SHA=d8927a98f1a099be41f270e050588ffe7c7c3ffe
git -C "$UP" init -q
git -C "$UP" fetch --depth 1 https://github.com/FlowLabsWorks/NetherNetProxy.git "$SHA"
git -C "$UP" checkout -q --detach FETCH_HEAD
[[ $(git -C "$UP" rev-parse HEAD) == "$SHA" ]]
cd "$UP"
go test ./...
for spec in 'arm64-v8a arm64 aarch64-linux-android26-clang' 'armeabi-v7a arm armv7a-linux-androideabi26-clang'; do
  read -r abi arch cc <<< "$spec"
  out="$ROOT/app/src/main/jniLibs/$abi"; mkdir -p "$out"
  GOOS=android GOARCH="$arch" GOARM=7 CGO_ENABLED=1 CC="$BIN/$cc" go build -trimpath -buildmode=pie -o "$out/libendernet.so" ./cmd/nethernet-proxy
done
mkdir -p "$ROOT/app/src/main/assets/upstream"
cp LICENSE "$ROOT/app/src/main/assets/upstream/NetherNetProxy-LICENSE.txt"
# List transitive modules for license review before public distribution.
go list -m all > "$ROOT/app/src/main/assets/upstream/dependencies.txt"
