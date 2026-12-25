#!/bin/sh
# The README's pictures, in the 99 Names README's style: the app icon, the App Store
# screenshots in rows without gaps, and the App Store header under them, all with square
# corners. Needs ImageMagick.
set -eu
cd "$(dirname "$0")/../.."
out=.github/readme
mkdir -p "$out/row"
# The corners the phone cuts from the icon are cut here too.
magick store/appstore-listing/assets/icon.png -resize 256x256 \( +clone -alpha extract -fill black -colorize 100 \
  -fill white -draw "roundrectangle 0,0 255,255 58,58" \) -alpha off -compose CopyOpacity -composite -strip "$out/icon.png"
for i in 01 02 03 04 05 06 07 09; do
  magick "store/appstore/iphone/$i.png" -resize 440x -strip -quality 90 "$out/row/$i.jpg"
done
magick store/appstore/header.png -resize 2048x -strip -quality 90 "$out/banner.jpg"
ls -la "$out" "$out/row"
