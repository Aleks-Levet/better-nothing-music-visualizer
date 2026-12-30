#!/bin/sh
set -eu

archive="${1:-/home/aleks/Downloads/Better Nothing Music Visualizer (translations).zip}"
repo_root="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
res_dir="$repo_root/app/src/main/res"
zones_dir="$repo_root/ZonesDotConfig-translations"
tmp_dir="$(mktemp -d)"
trap 'rm -rf -- "$tmp_dir"' EXIT HUP INT TERM

if [ ! -f "$archive" ]; then
    printf 'Translation archive not found: %s\n' "$archive" >&2
    exit 1
fi

unzip -q "$archive" \
    '*/strings.xml' \
    '*/preset_strings.xml' \
    -d "$tmp_dir"

for locale in ar fr hi hu it ja ru sk es-ES tr; do
    if [ ! -f "$tmp_dir/$locale/strings.xml" ]; then
        printf 'Missing %s/strings.xml in translation archive\n' "$locale" >&2
        exit 1
    fi
done

# Copy main app UI translations
for locale in ar fr hi hu it ja ru sk tr; do
    mkdir -p "$res_dir/values-$locale"
    mv -f -- "$tmp_dir/$locale/strings.xml" "$res_dir/values-$locale/strings.xml"
done

mkdir -p "$res_dir/values-es"
mv -f -- "$tmp_dir/es-ES/strings.xml" "$res_dir/values-es/strings.xml"

if [ -f "$res_dir/values-es-rES/strings.xml" ]; then
    mv -f -- "$res_dir/values-es-rES/strings.xml" "$res_dir/values-es/strings.xml"
    rmdir "$res_dir/values-es-rES" 2>/dev/null || true
fi

# Copy zones.config preset translations
for locale in ar fr hi hu it ja ru sk tr; do
    if [ -f "$tmp_dir/$locale/preset_strings.xml" ]; then
        mkdir -p "$zones_dir/values-$locale"
        mkdir -p "$zones_dir/$locale"
        cp -f -- "$tmp_dir/$locale/preset_strings.xml" "$zones_dir/values-$locale/preset_strings.xml"
        cp -f -- "$tmp_dir/$locale/preset_strings.xml" "$zones_dir/$locale/preset_strings.xml"
    fi
done

if [ -f "$tmp_dir/es-ES/preset_strings.xml" ]; then
    mkdir -p "$zones_dir/values-es"
    mkdir -p "$zones_dir/es"
    mkdir -p "$zones_dir/es-ES"
    cp -f -- "$tmp_dir/es-ES/preset_strings.xml" "$zones_dir/values-es/preset_strings.xml"
    cp -f -- "$tmp_dir/es-ES/preset_strings.xml" "$zones_dir/es/preset_strings.xml"
    cp -f -- "$tmp_dir/es-ES/preset_strings.xml" "$zones_dir/es-ES/preset_strings.xml"
fi

printf 'Successfully updated app strings and zones.config preset translations!\n'
