#!/bin/zsh
# Renders Rafeeq's icons (store/icons/rafeeq-icons.html, and rafeeq-star.html for "classic") with Chrome
# and writes every size both apps need: Android's launcher icons, their adaptive layers and the
# notification's small icon (android/app/src/main/res), iOS's app icons and the watch's, the pictures
# of them inside the apps, and Google Play's icon (store/listing/out/play-icon.png).
# "light" is the app's own icon; the others are chosen in Settings (LauncherIcon.kt, AppIcons.swift).
# Run again after changing either page.
set -euo pipefail
root=${0:A:h:h}
chrome="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
shot() { # page#hash, picture
  "$chrome" --headless=new --disable-gpu --hide-scrollbars --default-background-color=00000000 --user-data-dir="$tmp/chrome-$2" \
    --allow-file-access-from-files --virtual-time-budget=4000 --window-size=1024,1024 --screenshot="$tmp/$2.png" "file://$root/store/icons/$1" 2>/dev/null
}
icons=(light medium dark calligraphy moon)
for icon in $icons; do
  for layer in art fg bg mono tint; do shot "rafeeq-icons.html#$icon/$layer" $icon-$layer & done
  wait
done
for pair in day:art fg:fg bg:bg mono:mono; do shot "rafeeq-star.html#${pair%%:*}" classic-${pair#*:} & done
shot "rafeeq-icons.html#stat" stat &
wait
magick $tmp/classic-art.png -background '#16766F' -alpha remove -alpha off -colorspace Gray $tmp/classic-tint.png

res=$root/android/app/src/main/res
square=$tmp/square.png
magick -size 1024x1024 xc:none -fill white -draw 'roundrectangle 40,40 983,983 210,210' $square
assets=$root/ios/Rafeeq/Assets.xcassets
for icon in $icons classic; do
  name=ic_launcher_$icon picture=icon_$icon
  [[ $icon == light ]] && name=ic_launcher picture=logo
  # Android 8 and later: the two layers and the themed icon, at the sharpest density alone. The app's
  # own icon is in main, where the Quran app has its own over it; the choices are Rafeeq's alone.
  dir=$res/mipmap-xxxhdpi; [[ $icon != light ]] && dir=$root/android/app/src/rafeeq/res/mipmap-xxxhdpi
  mkdir -p $dir
  magick $tmp/$icon-bg.png -resize 432x432 -quality 94 $dir/${name}_background.webp
  magick $tmp/$icon-fg.png -resize 432x432 -define webp:lossless=true $dir/${name}_foreground.webp
  magick $tmp/$icon-mono.png -resize 432x432 -define webp:lossless=true $dir/${name}_monochrome.webp
  # Android 7: a square with round corners.
  magick $tmp/$icon-art.png $square -compose DstIn -composite -resize 192x192 -define webp:lossless=true $dir/$name.webp
  # Its picture inside the apps, clipped where it is shown.
  magick $tmp/$icon-art.png -background '#16766F' -alpha remove -alpha off -resize 384x384 -quality 92 $res/drawable-nodpi/$picture.webp
  cap=${(C)icon}
  mkdir -p $assets/Icon$cap.imageset
  magick $tmp/$icon-art.png -background '#16766F' -alpha remove -alpha off -resize 384x384 $assets/Icon$cap.imageset/Icon$cap.png
  echo "{\n  \"images\" : [ { \"filename\" : \"Icon$cap.png\", \"idiom\" : \"universal\" } ],\n  \"info\" : { \"author\" : \"xcode\", \"version\" : 1 }\n}" > $assets/Icon$cap.imageset/Contents.json
  # iOS: the same icon on a light and a dark Home Screen, and greys for a tinted one.
  set_=$assets/AppIcon$cap.appiconset; [[ $icon == light ]] && set_=$assets/AppIcon.appiconset
  mkdir -p $set_
  magick $tmp/$icon-art.png -background '#16766F' -alpha remove -alpha off $set_/AppIcon.png
  magick $tmp/$icon-tint.png -background black -alpha remove -alpha off -colorspace Gray $set_/AppIconTinted.png
  cat > $set_/Contents.json <<'J'
{
  "images" : [
    { "filename" : "AppIcon.png", "idiom" : "universal", "platform" : "ios", "size" : "1024x1024" },
    { "appearances" : [ { "appearance" : "luminosity", "value" : "dark" } ], "filename" : "AppIcon.png", "idiom" : "universal", "platform" : "ios", "size" : "1024x1024" },
    { "appearances" : [ { "appearance" : "luminosity", "value" : "tinted" } ], "filename" : "AppIconTinted.png", "idiom" : "universal", "platform" : "ios", "size" : "1024x1024" }
  ],
  "info" : { "author" : "xcode", "version" : 1 }
}
J
done
magick $assets/AppIcon.appiconset/AppIcon.png $root/ios/RafeeqWatch/Assets.xcassets/AppIcon.appiconset/AppIcon.png
for d in mdpi:24 hdpi:36 xhdpi:48 xxhdpi:72 xxxhdpi:96; do
  magick $tmp/stat.png -resize ${d#*:}x${d#*:} $res/drawable-${d%%:*}/ic_stat_rafeeq.png
done
# Google Play's icon: 512px, opaque; Play rounds its corners.
mkdir -p $root/store/listing/out
magick $assets/AppIcon.appiconset/AppIcon.png -resize 512x512 $root/store/listing/out/play-icon.png
[[ -n ${KEEP:-} ]] && cp $tmp/*.png $KEEP
echo "Icons written."
