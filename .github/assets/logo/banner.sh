#!/usr/bin/env bash
# usage: banner.sh TITLE.png EMERALD.png SKY_BANNER.png OUT.png  (ImageMagick 7): README header, 1800x600; the sky is render_sky.py --banner --pitch 14 --res 1800
# also writes OUT-subject.png, the transparent emerald and lettering used by the docs
set -euo pipefail
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
bash "$(dirname "$0")/fill.sh" "$1" "$t/title.png"
magick "$t/title.png" -filter Lanczos -resize x420 "$t/title.png"
magick "$2" -resize x440 "$t/gem.png"
tw=$(identify -format %w "$t/title.png"); gw=$(identify -format %w "$t/gem.png"); gap=60; x=$(( (1800-tw-gw-gap)/2 ))
magick -size 1800x600 xc:none "$t/gem.png" -geometry +$x+80 -composite "$t/title.png" -geometry +$((x+gw+gap))+90 -composite "$t/fg.png"
magick "$t/fg.png" -trim +repage "${4%.png}-subject.png"
magick "$3" -alpha off \( "$t/fg.png" -background black -shadow 50x14+0+12 -background none -compose over -flatten -crop 1800x600+0+0 +repage \) -compose over -composite "$t/fg.png" -composite \
  \( -size 1800x600 xc:black -fill white -draw 'roundrectangle 0,0 1799,599 36,36' \) -alpha off -compose CopyOpacity -composite -strip "$4"
