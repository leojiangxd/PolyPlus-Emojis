#!/usr/bin/env bash
# Pulls emoji changes from upstream PolyPlus (git remote `upstream`) into this repo.
#
#   tools/upstream-sync/sync.sh [ref]     ref defaults to upstream/main
#
# Every file in paths.tsv gets a 3-way merge (git merge-file): ours is the local file, base and theirs
# are the upstream file at UPSTREAM_COMMIT and at ref, both passed through rename_rules so the
# polyplus -> polyplusemojis renames cancel out. Upstream edits to code this repo cut come out as
# conflict markers. Upstream changes to unmapped emoji files and to build files are only reported.
#
# After a run: fix any conflict markers, build every target, then commit with the printed message.
#   tools/upstream-sync/sync.sh --rename < file   shows a file with the rename rules applied
set -euo pipefail

rename_rules() {
    sed -E \
        -e 's/org\.polyfrost\.polyplus\.client\.emoji/org.polyfrost.polyplusemojis.emoji/g' \
        -e 's/org\.polyfrost\.polyplus\.mixin\.client/org.polyfrost.polyplusemojis.mixin/g' \
        -e 's/org\.polyfrost\.polyplus\.mixin\.compat/org.polyfrost.polyplusemojis.mixin.compat/g' \
        -e 's/org\.polyfrost\.polyplus\.compat\.ChattingButtonRow/org.polyfrost.polyplusemojis.compat.ChattingButtonRow/g' \
        -e 's/^package org\.polyfrost\.polyplus\.compat$/package org.polyfrost.polyplusemojis.compat/' \
        -e 's/^package org\.polyfrost\.polyplus\.test$/package org.polyfrost.polyplusemojis/' \
        -e 's/import org\.polyfrost\.polyplus\.client\.PolyPlusConfig$/import org.polyfrost.polyplusemojis.PolyPlusEmojisConfig/' \
        -e 's/PolyPlusConfig\.showChatEmoji/PolyPlusEmojisConfig.showChatEmoji/g' \
        -e 's/polyplus:emoji\//polyplus_emojis:emoji\//g' \
        -e 's/\("polyplus", "(emoji|textures\/emoji)/("polyplus_emojis", "\1/g' \
        -e 's#assets/polyplus([/):])#assets/polyplus_emojis\1#g' \
        -e "s/'assets', 'polyplus'\)/'assets', 'polyplus_emojis')/g" \
        -e 's/polyplus\$/polyplusemojis$/g' \
        -e 's/POLYPLUS_/EMOJIS_/g'
}

if [[ "${1:-}" == "--rename" ]]; then
    rename_rules
    exit 0
fi

cd "$(git rev-parse --show-toplevel)"
here=tools/upstream-sync
state=$here/UPSTREAM_COMMIT

if [[ -n "$(git status --porcelain)" ]]; then
    echo "Working tree is not clean. Commit or stash first." >&2
    exit 1
fi

git fetch --quiet upstream
base=$(tr -d '[:space:]' < "$state")
target=$(git rev-parse --verify "${1:-upstream/main}^{commit}")
if [[ "$base" == "$target" ]]; then
    echo "Already up to date with ${1:-upstream/main} (${target:0:8})."
    exit 0
fi

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

merged=() conflicted=() reported=()
mapped_upstream=()

while IFS=$'\t' read -r up local; do
    [[ -z "$up" || "$up" == \#* ]] && continue
    mapped_upstream+=("$up")
    base_blob=$(git rev-parse --verify --quiet "$base:$up" || true)
    target_blob=$(git rev-parse --verify --quiet "$target:$up" || true)
    [[ "$base_blob" == "$target_blob" ]] && continue
    if [[ -z "$target_blob" ]]; then
        reported+=("$up: deleted or moved upstream, $local left as is")
        continue
    fi
    if [[ -z "$base_blob" ]]; then
        reported+=("$up: new upstream, $local left as is")
        continue
    fi

    if [[ "$up" == *.png ]]; then
        if [[ "$(git rev-parse "HEAD:$local")" == "$base_blob" ]]; then
            git cat-file blob "$target_blob" > "$local"
            merged+=("$local")
        else
            conflicted+=("$local (binary, changed here and upstream: pick one by hand)")
        fi
        continue
    fi

    # HEAD's copy, not the working file, so all three sides share line endings
    git cat-file blob "HEAD:$local" > "$tmp/ours"
    git cat-file blob "$base_blob" | rename_rules > "$tmp/base"
    git cat-file blob "$target_blob" | rename_rules > "$tmp/theirs"
    if git merge-file -L local -L "upstream ${base:0:8}" -L "upstream ${target:0:8}" "$tmp/ours" "$tmp/base" "$tmp/theirs"; then
        merged+=("$local")
    else
        conflicted+=("$local")
    fi
    cp "$tmp/ours" "$local"
done < "$here/paths.tsv"

# Upstream changes that touch emoji outside the mapped files: new emoji files or new call sites
while read -r path; do
    printf '%s\n' "${mapped_upstream[@]}" | grep -qxF "$path" && continue
    reported+=("$path: changes something emoji related, not mapped (check by hand)")
done < <({ git diff --name-only -G '[Ee]moji' "$base" "$target"; git diff --name-only "$base" "$target" | grep -i emoji; } | sort -u)

build_changes=$(git diff --stat "$base" "$target" -- build.gradle.kts settings.gradle.kts 'stonecutter.*' gradle .github)

echo "$target" > "$state"

echo "Synced upstream ${base:0:8}..${target:0:8}"
printf 'merged:     %s\n' "${merged[@]:-none}"
printf 'CONFLICT:   %s\n' "${conflicted[@]:-none}"
printf 'check:      %s\n' "${reported[@]:-none}"
if [[ -n "$build_changes" ]]; then
    echo "Build/CI files changed upstream (port by hand if relevant):"
    echo "$build_changes"
fi
echo
echo "Commit message: chore: sync emoji changes from upstream ${base:0:8}..${target:0:8}"
[[ ${#conflicted[@]} -eq 0 ]]
