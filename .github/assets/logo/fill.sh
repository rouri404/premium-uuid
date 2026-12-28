#!/usr/bin/env bash
# usage: fill.sh TITLE.png OUT.png  (ImageMagick 7): fills the holes and slits between letters with the outline colour,
# so the background does not show through. The border keeps the closing away from the image edges, where it would
# leave square tabs on the outline.
set -euo pipefail
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
magick "$1" -trim +repage -bordercolor none -border 80 "$t/a.png"
read -r w h < <(identify -format '%w %h\n' "$t/a.png"); split=$((h*42/100))   # PREMIUM above, UUID below
magick "$t/a.png" -alpha extract -threshold 50% "$t/m.png"
magick "$t/m.png" -type TrueColor -fill red -draw 'color 0,0 floodfill' -fill white -opaque black -fill black +opaque white \
  \( "$t/m.png" -negate \) -compose darken -composite -colorspace gray "$t/holes.png"
magick "$t/m.png" -morphology Close "Rectangle:$((w/40*2+1))x1" -fill black -draw "rectangle 0,0 $w,$split" "$t/slits.png"
magick "$t/holes.png" "$t/slits.png" -compose lighten -composite -morphology Dilate Square:2 "$t/grow.png"
# the grown fill only counts where the lettering is, plus the holes and slits themselves
magick "$t/holes.png" "$t/slits.png" -compose lighten -composite \( "$t/grow.png" "$t/m.png" -compose darken -composite \) -compose lighten -composite "$t/fill.png"
magick -size "${w}x${h}" xc:'#041A07' -fill black -draw "rectangle 0,0 $w,$split" "$t/fill.png" -alpha off -compose CopyOpacity -composite \
  "$t/a.png" -compose over -composite -trim +repage -depth 8 "$2"
