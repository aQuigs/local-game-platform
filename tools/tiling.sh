#!/bin/bash
# Makes app/src/main/res/drawable-nodpi/tiling.webp, a square of Blokus in each color, from Geeky Hobbies' photo of a game that has ended
# (www.geekyhobbies.com/wp-content/uploads/2026/02/Blokus-End-of-Game.jpg), given as $1: each square is straightened from its corners in the photo, and its
# middle lit and its edges darkened a little more, for the light in the plastic to show on squares as small as a phone's. Needs ffmpeg and cwebp.
set -e
out=$(mktemp -d)

# In the order the colors play in, each by its corners: top left, top right, bottom left and bottom right
while read -r color corners; do
    IFS=: read -r x0 y0 x1 y1 x2 y2 x3 y3 <<< "$corners"
    light="clip((120-max(abs(X-48),abs(Y-50))*4)/40,0,1)"
    lit=$(for channel in r g b; do printf "%s" "$channel='clip($channel(X,Y)*(0.84+0.16*$light)+26*$light,0,255)':"; done)
    ffmpeg -loglevel error -y -i "$1" -vf "format=gbrp,perspective=x0=$x0:y0=$y0:x1=$x1:y1=$y1:x2=$x2:y2=$y2:x3=$x3:y3=$y3:sense=source:interpolation=cubic,scale=96:96:flags=area,colorlevels=rimax=.82:gimax=.82:bimax=.84,geq=${lit%:}" "$out/$color.png"
done <<'END'
blue 627:871:705:871:609:935:690:935
yellow 1919:1031:2004:1031:1933:1104:2021:1104
red 758:1011:844:1011:744:1090:833:1090
green 581:1009:665:1009:568:1089:651:1089
END

ffmpeg -loglevel error -y -i "$out/blue.png" -i "$out/yellow.png" -i "$out/red.png" -i "$out/green.png" -filter_complex "hstack=inputs=4" "$out/tiling.png"
cwebp -quiet -q 92 "$out/tiling.png" -o "${2:-$(dirname "$0")/../app/src/main/res/drawable-nodpi/tiling.webp}"
