#!/usr/bin/env bash
set -euo pipefail
out="$1"
checkout="$2"
commit=6cb085bb2721ecada6deae771be78fa5deb213b1
git init -q "$checkout"
git -C "$checkout" remote add origin https://github.com/snejka1915/snejka1915.github.io.git
git -C "$checkout" fetch --depth=1 origin "$commit"
git -C "$checkout" checkout --detach FETCH_HEAD
test "$(git -C "$checkout" rev-parse HEAD)" = "$commit"
mkdir -p "$out"
# Keep the entire PS4 host trees (including backup) rather than guessing payload dependencies.
git -C "$checkout" archive HEAD | tar -x -C "$out"
python3 scripts/prepare-snejka.py "$out"
