#!/bin/bash
# Makes app/src/main/res/drawable-nodpi/makutacards.webp, the Toa playcards of Quest for Makuta, from BrickLink's photos of them
# (catalog items 00747card01 to 00747card06, at img.bricklink.com/ItemImage/GN/0/<item>.png), saved in the folder given:
# each card is straightened from its corners in its photo and turned on its side, as it takes less of a phone's height so, and they lie
# side by side in the order of the game's Toa. Needs ffmpeg and cwebp.
set -e
photos=$1
out=$(mktemp -d)

# Each photo's card, by its corners: top left, top right, bottom left and bottom right; Onua's top right is from the others' slant
while read -r item corners; do
    IFS=: read -r x0 y0 x1 y1 x2 y2 x3 y3 <<< "$corners"
    ffmpeg -loglevel error -y -i "$photos/$item.png" -vf "perspective=x0=$x0:y0=$y0:x1=$x1:y1=$y1:x2=$x2:y2=$y2:x3=$x3:y3=$y3:sense=source:interpolation=cubic,scale=320:550:flags=lanczos,transpose=clock" "$out/$item.png"
done <<'EOF'
00747card06 203.5:33.9:436.6:34.0:159.2:455.0:489.4:455.0
00747card01 216.0:23.3:456.2:25.5:172.6:462.3:516.0:463.7
00747card03 208.7:33.6:442.7:34.7:165.2:461.0:497.8:461.0
00747card05 207.2:15.2:452.9:18.4:156.8:460.9:513.8:463.0
00747card04 216.3:41.6:454.5:42.5:174.1:456.9:513.9:460.5
00747card02 207.3:28.4:447.3:29.2:160.3:462.0:507.6:462.0
EOF

# Tahu, Gali, Lewa, Pohatu, Onua and Kopaka
ffmpeg -loglevel error -y -i "$out/00747card06.png" -i "$out/00747card01.png" -i "$out/00747card03.png" -i "$out/00747card05.png" -i "$out/00747card04.png" -i "$out/00747card02.png" \
    -filter_complex "hstack=inputs=6" "$out/makutacards.png"
cwebp -quiet -q 80 "$out/makutacards.png" -o "$(dirname "$0")/../app/src/main/res/drawable-nodpi/makutacards.webp"
