#!/usr/bin/env bash
# Disposable CI device. The PR tests a clean debug install. On protected main
# install the exact public Alpha 6 first and upgrade in place without clearing data.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
case "$1" in
  signed) apk=apk/EnderLink.apk ;;
  debug) apk=apk/app-debug.apk ;;
  *) exit 2 ;;
esac
pkg=com.olan.enderlink
tools="$ANDROID_HOME/build-tools/35.0.0"
"$tools/apksigner" verify --print-certs "$apk" > "$RUNNER_TEMP/new-cert"
"$tools/aapt" dump badging "$apk" > "$RUNNER_TEMP/badging"
grep -F "package: name='$pkg' versionCode='7' versionName='0.1.0-alpha.7'" "$RUNNER_TEMP/badging"
unzip -tq "$apk"
for abi in arm64-v8a armeabi-v7a; do
  unzip -Z1 "$apk" "lib/$abi/libendernet.so"
done
unzip -Z1 "$apk" assets/upstream/THIRD_PARTY_NOTICES.txt
if [[ "$1" == signed ]]; then
  ! grep -q '^application-debuggable' "$RUNNER_TEMP/badging" || exit 1
  (cd apk && sha256sum --check SHA256SUMS && jq -e '.versionCode == 7' EnderLink-vc7.json)
  curl --fail --silent --show-error --location --proto '=https' --retry 3 --max-time 90 \
    -o "$RUNNER_TEMP/alpha6.apk" https://github.com/olanvictor/EnderLink/releases/download/v0.1.0-alpha.6/EnderLink.apk
  echo "86cbada3e233b7d4e3fe6ec1c22e16792d624b57817e930bc81fffd97c4afa3f  $RUNNER_TEMP/alpha6.apk" | sha256sum --check
  "$tools/apksigner" verify --print-certs "$RUNNER_TEMP/alpha6.apk" > "$RUNNER_TEMP/old-cert"
  for version in old new; do
    grep -E '^Signer #[0-9]+ certificate SHA-256 digest:' "$RUNNER_TEMP/$version-cert" > "$RUNNER_TEMP/$version-sha"
    test "$(wc -l < "$RUNNER_TEMP/$version-sha")" = 1
  done
  cmp "$RUNNER_TEMP/old-sha" "$RUNNER_TEMP/new-sha"
  echo "Same signing certificate as the official Alpha 6."
fi
# Grant the current runner user access only to this VM's KVM device.
if [[ ! -w /dev/kvm ]]; then sudo chown "$(id -u)" /dev/kvm; fi
image='system-images;android-30;google_apis;x86_64'
sdkmanager --install 'emulator' "$image" > "$RUNNER_TEMP/sdk-install.log"
echo no | avdmanager create avd -f -n enderlink -k "$image"
adb start-server
"$ANDROID_HOME/emulator/emulator" @enderlink -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader -memory 2048 > "$RUNNER_TEMP/emulator.log" 2>&1 &
pid=$!
trap 'adb emu kill >/dev/null 2>&1 || true' EXIT
if ! timeout 210 bash -c 'adb wait-for-device; until [[ $(adb shell getprop sys.boot_completed | tr -d "\r") == 1 ]]; do sleep 2; done'; then
  tail -n 50 "$RUNNER_TEMP/emulator.log"
  exit 1
fi
kill -0 "$pid"
adb shell getprop ro.product.cpu.abilist
adb shell input keyevent 82
function check_activity() {
  adb shell am start -W -n "$pkg/.MainActivity" | tee "$RUNNER_TEMP/launch"
  grep -q "Status: ok" "$RUNNER_TEMP/launch"
  sleep 3
  adb shell dumpsys package "$pkg" > "$RUNNER_TEMP/installed"
  grep -F "versionName=0.1.0-alpha.$1" "$RUNNER_TEMP/installed"
  adb shell pidof "$pkg"
}
if [[ "$1" == signed ]]; then
  adb install "$RUNNER_TEMP/alpha6.apk"
  check_activity 6
fi
adb install -r "$apk"
check_activity 7
echo "Android app launched. This does not test Xbox gameplay."
