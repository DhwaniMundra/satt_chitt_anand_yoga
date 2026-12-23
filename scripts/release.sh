#!/usr/bin/env bash
# Makes a release on the machine that holds the release key (.local/release/) and the live web app's URL
# (.local/live_backend_url.txt): builds the signed APK, checks that it is signed with the key of the last published
# release, so that it installs over it as an update, and with --publish tags the commit and publishes the GitHub
# release with the APK, its notes taken from docs/releases/v<version>.md.
#   scripts/release.sh             builds and checks; nothing is tagged or published
#   scripts/release.sh --publish   the same, then the tag v<version> and the GitHub release
#   scripts/release.sh --apk FILE  checks an APK built before, with no build (add --publish to publish that one)
# It never makes a key: without the key of the last release it stops (scripts/build_app.sh would make a new one, and
# an app signed with a new key cannot update the one on the students' phones).
set -euo pipefail
source "$(dirname "$0")/env.sh"
cd "$SCA_ROOT"
stop() { echo "release.sh: $*" >&2; exit 1; }

publish=0; apk=""
while [[ $# -gt 0 ]]; do
    case "$1" in
        --publish) publish=1 ;;
        --apk) apk="${2:-}"; [[ -f "$apk" ]] || stop "no such APK: $apk"; shift ;;
        *) stop "unknown argument: $1" ;;
    esac
    shift
done

version="$(sed -n 's/^ *versionName = "\(.*\)"/\1/p' android/app/build.gradle.kts)"
tag="v$version"
notes="docs/releases/$tag.md"
[[ -f "$notes" ]] || stop "missing $notes: the release's notes"
gh auth status > /dev/null 2>&1 || stop "gh is not signed in to GitHub (gh auth login)"
if [[ $publish == 1 ]]; then
    [[ -z "$(git status --porcelain)" ]] || stop "there are changes not committed: the tag would not be what was built"
    git fetch --quiet origin --tags
    git rev-parse -q --verify "refs/tags/$tag" > /dev/null && stop "the tag $tag exists already"
    [[ -n "$(git branch -r --contains HEAD)" ]] || stop "this commit is not on GitHub yet: push it first"
fi

if [[ -z "$apk" ]]; then
    [[ -f .local/release/release.jks && -f .local/release/signing.properties ]] ||
        stop "the release key is not here (.local/release/release.jks, signing.properties). Release from the machine that made the last release, or copy both files from it. Do not make a new key."
    [[ -s .local/live_backend_url.txt ]] || stop "missing .local/live_backend_url.txt: the live web app's URL, on one line"
    apk="$(scripts/build_app.sh --release | tail -n 1)"
    [[ -f "$apk" ]] || stop "the build gave no APK"
fi

# The same key as the last published release: its APK's signing certificate against this one's.
apksigner=""
for tool in "$ANDROID_HOME"/build-tools/*/apksigner "$ANDROID_HOME"/build-tools/*/apksigner.bat; do
    if [[ -f "$tool" ]]; then apksigner="$tool"; fi
done
[[ -n "$apksigner" ]] || stop "no apksigner in $ANDROID_HOME/build-tools"
certificate() { "$apksigner" verify --print-certs "$1" | tr -d '\r' | sed -n 's/^Signer #1 certificate SHA-256 digest: //p'; }
last="$(gh release view --json tagName --jq .tagName)"
before="$(mktemp -d)"
trap 'rm -rf "$before"' EXIT
gh release download "$last" --pattern '*.apk' --dir "$before"
old="$(find "$before" -name '*.apk' | head -n 1)"
[[ -n "$old" ]] || stop "the release $last has no APK to compare with"
theirs="$(certificate "$old")"
ours="$(certificate "$apk")"
[[ -n "$ours" && -n "$theirs" ]] || stop "could not read a signing certificate (this APK: '$ours', $last: '$theirs')"
[[ "$ours" == "$theirs" ]] || stop "this APK is signed with another key than $last, and would not install over it. Not published. ($ours, not $theirs)"
echo "signed with the key of $last: $apk"

if [[ $publish == 0 ]]; then
    echo "built and checked; nothing published. To publish: scripts/release.sh --publish"
    exit 0
fi
git tag -a "$tag" -m "Satt Chitt Anand $tag"
git push origin "refs/tags/$tag"  # by its full name: a branch may be called the same
gh release create "$tag" "$apk" --title "Satt Chitt Anand $tag" --notes-file "$notes"
echo "published $tag"
