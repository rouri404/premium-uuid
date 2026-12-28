#!/usr/bin/env bash
# usage: compose.sh TITLE.png GEM.png WALL.png OUTDIR [sky]  (ImageMagick 7)
set -euo pipefail
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
# gem: trim, size, black contour like the lettering's own outline
magick "$2" -trim +repage -resize x590 -bordercolor none -border 16 \
  \( +clone -alpha extract -morphology Dilate Square:9 -background black -alpha shape \) +swap -compose over -composite "$t/gem.png"
magick "$1" -trim +repage -filter Lanczos -resize 968x "$t/title.png"
h=$(identify -format %h "$t/title.png"); y=$((1024-34-h))
magick -size 1024x1024 xc:none "$t/gem.png" -gravity north -geometry +0+26 -composite \
  "$t/title.png" -gravity north -geometry +0+$y -composite "$t/raw.png"
# black fill behind the slits between letters, so no page colour shows through
magick "$t/raw.png" \( +clone -alpha extract -threshold 50% -morphology Close Square:6 -background '#000A03' -alpha shape \) \
  +swap -compose over -composite "$t/subject.png"
if [ "${5:-wall}" = sky ]; then
  magick "$3" -alpha off "$t/bg.png"; sh=50x14+0+12
else
magick "$3" -alpha off -modulate 115,135 \( -size 1024x1024 radial-gradient:white-gray45 \) -compose multiply -composite \
  \( -size 900x900 radial-gradient:'#0E8A3C'-black -background black -gravity north -extent 1024x1024 \) -compose screen -composite "$t/bg.png"; sh=85x16+0+14
fi
magick "$t/bg.png" \
  \( "$t/subject.png" -background black -shadow "$sh" -background none -compose over -flatten -crop 1024x1024+0+0 +repage \) -compose over -composite \
  "$t/subject.png" -compose over -composite -strip "$4/logo-1024.png"
magick "$4/logo-1024.png" -filter Lanczos -resize 512x512 -strip -depth 8 -define png:compression-level=9 "$4/logo-512.png"
magick "$t/subject.png" -trim +repage -strip "$4/logo-transparent.png"
