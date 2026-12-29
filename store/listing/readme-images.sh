#!/bin/sh
# The README's pictures: the app icon, and the screens of both phones without their status bars.
#   ./readme-images.sh <captures>
# <captures> has android/ and iphone/, each with the five screens below as PNGs. Use a big city
# for the location (Lahore), not your own. Needs ImageMagick.
set -eu
captures=$(cd "$1" && pwd)
cd "$(dirname "$0")/../.."
out=.github/readme
# The corners the phone cuts from the icon are cut here too.
magick store/appstore-listing/assets/icon.png -resize 256x256 \( +clone -alpha extract -fill black -colorize 100 \
  -fill white -draw "roundrectangle 0,0 255,255 58,58" \) -alpha off -compose CopyOpacity -composite -strip "$out/icon.png"
for phone in android iphone; do
  mkdir -p "$out/screens/$phone"
  for screen in home name-of-the-day names name home-urdu; do
    # An iPhone's status bar is cut off; Android's captures come without one and get a little room.
    if [ "$phone" = iphone ]; then tall=1060 edge="-gravity North -chop 0x160"; else tall=1144 edge="-gravity North -background %[pixel:p{2,2}] -splice 0x36"; fi
    magick "$captures/$phone/$screen.png" $edge +repage -resize 520x -crop 520x$tall+0+0 +repage \
      \( +clone -alpha extract -fill black -colorize 100 -fill white -draw "roundrectangle 0,0 519,$((tall - 1)) 36,36" \) \
      -alpha off -compose CopyOpacity -composite -strip -colors 256 "PNG8:$out/screens/$phone/$screen.png"
  done
done
ls -la "$out" "$out"/screens/*
