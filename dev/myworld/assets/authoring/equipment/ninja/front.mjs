// Classic front stand. The top-left of each block is in full canvas coordinates.
// 0–5 = fixed dark cloth, a–f = tunic, A–F = rank cloth, s/t/u = skin.
import { mkdirSync, writeFileSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { spawnSync } from 'node:child_process';
import assert from 'node:assert/strict';

const width = 64, height = 102;
const pixels = Array(width * height).fill('.');
const shades = [19, 31, 46, 64, 87, 115];
const palette = { s: [149, 68, 48], t: [211, 113, 78], u: [231, 147, 97] };
for (const [keys, values] of [
  ['012345', shades], ['abcdef', [25,39,56,74,97,127]],
  ['ABCDEF', [34,55,81,112,149,187]]
]) {
  [...keys].forEach((k,i) => { palette[k] = Array(3).fill(values[i]); });
}
function draw(x,y,block) {
  block.trimEnd().split('\n').forEach((row,j) => {
    [...row].forEach((key,i) => {
      if (key === '.') return;
      assert(key in palette && x+i < width && y+j < height, row);
      pixels[(y+j)*width+x+i] = key;
    });
  });
}

// Split-toed boots and overlapping shin wraps. The screen-left leg is nearer.
draw(17,74,
`....222222111
....333332211
...2444443321
...2333333221
...2222222111
...2344433221
...2333344321
...2222222221
..2344443321
..2233333321
..2222222111
..2334443321
..2333333321
..2222221111
...233332211
...222333211
....2222221
....1111111
....1222221
....1333221
...23332211
..233322211
.2332222111
2322132211
2211122111
111011111
.0000000`);
draw(33,72,
`1222222211
1222333221
1233444321
1222233321
1122222221
1223333321
1234333221
1222222211
.123333321
.123344321
.122222221
.122233221
.123333221
.12222221
.12223321
.11222221
.01111111
.01222221
.012332211
.012333211
.012231221
.012211211
.011110111
..0000000
...00000`);

// Loose trousers gather over the greaves.
draw(18,54,
`....bbbbbbbbbbbbbbbbbbbb
...ccccccccccbbbbbbbbbbbb
...dddddcccccbbbbccccccbb
...dddddddccccbbccccccccb
...deddddddcccbbcccddcccb
...deddddcccccbbcccddcccb
...edddccccccbbbccdddcccbb
..cddddccccbbbaabccddcccbb
..dddccdddccbaaabccddccccb
..ddccdddccbaaaabccdddcccb
..dccdddddcbaaaabcccddcccb
..ccddddcccbaaaabcccddcccb
..cddddccccbba.abcccddcccb
..cdddcccccbb..abcccddcccb
.cdddccccccbb..abcccddcccb
.cddccddccbb...abcccddcccb
.ddccdddccbb...abbccddcccb
.dccddddccbb...abbcccccdbb
.ccddddcccbb...abbbccccbbb
.cdddccccbbb....abcddccbbb
.bcccccddcbb....abcccccbb
..bccdddccbb.....abbbbbb
..bcccccbbb
...bbbbbbb`);

// Sleeves, wraps and fingerless gloves. Leave the grip at (17,61).
draw(12,26,
`..........deeed
.........deeedc
........deeddcb
.......deeeedcb
......deeedddcb
.....deeedddcb
.....eeedddcb
....deedddccb
....eedddccb
...deeddccbb
...eddcccbba
..dddccbbba
..dddddccb
..ddeedccb
..ccccccbb
..bbbbbbb
.24443321
.23334421
.22222221
.23443321
.23334421
.22222211
.2344321
.2333421
.2222221
.2334321
.1222211
.12332111
..12332211
..123322221
..123322111
..122221ts
..1122211s
...t11211t
...ut11tts
...tuttts
...sttts
....sts`);
draw(37,26,
`bcccc
bccccd
bbcccdd
bbccdddd
.bcccdddc
.bbccdddcc
..bccdddcc
..bbccdddcc
...bccdddcc
...bbccdddcc
....bbccdddc
....abcccddcc
.....abbccccb
.....abbbcccb
......bcccccb
......abbbbba
.......1233321
.......1233221
.......1222221
.......1233321
.......1233221
.......1222221
.......1233321
.......1233321
.......1222221
.......1233321
.......1222221
.......1122221
......11232221
......11222211
......t1122211
.......t11111s
........sttts
.........sts`);

// Wrap jacket with the wearer's left lapel crossing over the right.
draw(21,24,
`......bbbbbbbbbb
....cddddccccccbbb
...deeedddcccccbbbb
..deeeedddccccccbbbc
.deeeeedddccccccbbbcc
.eeeeeddddccccccbbccc
.deeedddddccccccccccb
.dedddddddcccccccccbb
.cddddddddcccccccccbb
.bddddddddcccccccccbb
.bddddddddccccccccbbb
.bcddddddddcccccccbbb
.bcdddddddddcccddcbbb
.bcdddddddddcccddccbb
.bcdddddddcccccdcccbb
.bcddddddccccccccccbb
.bccddddccccccccccbbb
.bccccccccccccccbbbb
.bccdddddcccbbbbbbcb
..cddddddddccccccccb
..cdddddddddcccccccb
..ccdddddddcccccccbb
..bccddddcccccccccbb
..bccccccccccccccbbb
..bcccccccddddccbbbb
..bcddddddddcccbbbcb
..bccddddccccccccccb
..bbbbbbbbbbbbbbbbbb
..bbbbbbbbbbbbbbbbbb
..bbbbbbbbbbbbbbbbbb
..bbbbbbbbbbbbbbbbbbb
.cccddddddddcccccccbb
.cddddddddddccccccbbb
.cdddddddddcccccccbbb
.cdddddddddccccccbabb
ccddddddddccccccbbabb
cdddddddcccccccbbbbbb
ccccccccccccbbbbb..bb
bbbbbbbbbbbbbb`);
draw(24,26,
`1cdecccccbbbba
13cdecccccbba1
.13cdecccbbba1
.133cdeccbbba1
..134cdecbbba1
..1334cdebbba1
...1334cdebba1
....1334cdbba
.....1334cbb
......1334cb
.......1334`);
draw(22,26,
`..............cded2
..............dedc1
.............cdddc1
.............dedc1
............cdddc1
............dedc1
...........cdddc1
..........cdddc1
.........cdddc1
........ceddc1
.......ceddc1
......ceddc1
.....ceddc1
....ceddc1
...ceddc1
..ceddc1
.ceddc1
ceddc1
eddc1
ddc1
dc1
c1`);

// Wide sash and its two hanging ends on the wearer's left hip.
draw(22,50,
`.ABBBBBBBBBBBBBBBBA
BEEEEEEDDDDDDDDDDCBA
DDDEEEEEEEDDDCCCCCCB
CCCCCDDDDDDDCCCCBCBA
.CDDDDDDDCCCCCCCCCBA
.BCCCCCDDDDDDDCCCCBA
..BBBBBCCCCCCCCBBBA
.....AAAAAAAAAA`);
draw(35,52,
`..ABCDC
.ADEEDCB
.ACCDCCA
..ACDCBA
..ACDCCBA
..ACDCCBA
..ACDCBCBA
..ACDCBCBA
..BCDCBCBBA
..CDDCABCBBA
.BCDCB.ABCBA
.CDDCB..ABBA
.CDCCA...AA
BCDCA
CDCB
CCC
CB`);

// Ties behind the hood, with an asymmetric forked silhouette.
draw(8,14,
`..............BCCB
.............BCDDC
............BCDDCB
...CDDDDDCCCDDDCB
.BCCCBCCDDDDCCBA
.BB....ABCCCBA
.........BCDBA
........BCDCBA
.......BCDCBA
.......CDCBA
......BCCBA
......BBA`);
// Hood, brow band, eye slit and face veil.
draw(22,7,
`.......333333
.....3444443332
....344433333322
...34433333333221
..3443333333322221
..3433333322222221
.BDEEEEEEDDDDDCCCCB
.CDDDDDDDDDDCCCBBBA
.CCCCCCCCCCCCBBBBAA
.210000000000000012
.21tsssttutssssts11
.21tus0tuutt0stts11
.21tuutt3432uutts11
.21st344333332tss11
.221344433333322111
.221333333322222111
.121222222222211111
.112233333222211112
..1122222222111111
..2111111111111112
...22223333322221
....222222222111
.....1111111111`);
// Cowl sits above the overlapping jacket.
draw(23,24,
`..21..........122
.2321........11221
.33322111111122221
.23443333333222211
.22333444433222111
..122233333221111
...1122222221111
.....111111111`);

export const sprite = { width, height, pixels: pixels.join(''), palette };
const dest = process.argv[2];
assert(dest, 'Pass the resolved art output directory');
mkdirSync(dest, {recursive:true});
const raw = Buffer.from(pixels.flatMap(k => k === '.' ? [0,0,0,0] : [...palette[k],255]));
const result = spawnSync('ffmpeg',['-v','error','-f','rawvideo','-pix_fmt','rgba','-s','64x102',
  '-i','-','-frames:v','1','-threads','1','-y',join(dest,'ninja-front.png')],{input:raw});
if(result.status !== 0) throw result.error || Error(result.stderr.toString());
const html = readFileSync(new URL('preview.html',import.meta.url),'utf8');
writeFileSync(join(dest,'index.html'),html.replace('/*SPRITE*/null',JSON.stringify(sprite)));
