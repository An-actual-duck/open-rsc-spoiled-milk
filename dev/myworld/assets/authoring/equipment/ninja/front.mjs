// Classic front stand. The top-left of each block is in full canvas coordinates.
// 0–5 = fixed cloth, a–f = grayscale mask, A–F = secondary blue mask.
import { mkdirSync, renameSync } from 'node:fs';
import { join } from 'node:path';
import { spawnSync } from 'node:child_process';
import assert from 'node:assert/strict';
import { idle } from "./idle.mjs";
import { combat } from "./combat.mjs";
import { walk } from "./walk.mjs";

const width = 64, height = 102;
const parts = {};
function slot(name) {
  return parts[name] = Array(width * height).fill('.');
}
const boots = slot('boots'), trousers = slot('trousers'), tunic = slot('tunic');
const wraps = slot('wraps'), hood = slot('hood');
const shades = [19, 31, 46, 64, 87, 115];
const palette = {};
for (const [keys, values] of [
  ['012345', shades], ['abcdef', [25,39,56,74,97,127]],
  ['ABCDEF', [34,55,81,112,149,187]]
]) {
  [...keys].forEach((k,i) => {
    const v = values[i];
    if (/\d/.test(k)) palette[k] = [v, v+1, v+1]; // Neutral, bypass both masks.
    else if (k === k.toUpperCase()) palette[k] = [v+1,v+1,255];
    else palette[k] = [v+1,v+1,v+1];
  });
}
function draw(pixels,x,y,block) {
  block.trimEnd().split('\n').forEach((row,j) => {
    [...row].forEach((key,i) => {
      if (key === '.') return;
      assert(key in palette && x+i < width && y+j < height, row);
      pixels[(y+j)*width+x+i] = key;
    });
  });
}

// Split-toed boots and overlapping shin wraps. The screen-left leg is nearer.
draw(boots,17,74,
`...2222222111
...2333332211
...2444443321
...2333333221
...2222222111
...2344433221
...2333344321
..22222222221
..2344443321
..2233333321
..2222222111
..2334443321
..2333333321
..2222221111
..2233332211
...222333211
...22222221
....1111111
....1222221
....1333221
..223332211
.2233322211
22332222111
2322132211
2211122111
111011111
.0000000`);
draw(boots,33,72,
`1222222211
1222333221
1233444321
1222233321
1122222221
1223333321
1234333221
1222222211
1123333321
1123344321
1122222221
1122233221
1123333221
1122222211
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
draw(trousers,18,54,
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
..cddddccccbbaaabcccddcccb
..cdddcccccbbaaabcccddcccb
.cdddccccccbb.aabcccddcccb
.cddccddccbbb..abcccddcccb
.ddccdddccbbb..abbccddcccb
.dccddddccbbb..abbcccccdbb
.ccddddcccbbb..abbbccccbbb
.cdddccccbbb...aabcddccbbb
.bcccccddcbb....abcccccbb
..bccdddccbb.....abbbbbb
..bcccccbbb
...bbbbbbb`);

// Classic draws trousers over boots. The shin bindings belong to the trousers.
for (let y=74; y<=91; y++) for (let x=17; x<=43; x++) {
  const p = y*width+x;
  if ((x<32 || y<=87) && trousers[p]==='.') trousers[p]=boots[p];
}


// Sleeves, wraps and fingerless gloves. Leave the grip at (17,61).
draw(tunic,12,26,
`.........ddeeed
.......dddeeedc
......dddeeddcb
.....dddeeeedcb
....dddeeedddcb
...dddeeedddcb
..dddeeedddcb
..dddeedddccb
.dddeedddccb
.dddeeddccbb
.ddeddcccbba
.ddddccbbba
..dddddccb
..ddeedccb
.cccccccbb
.cbbbbbbb`);
draw(wraps,12,42,
`.24443321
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
..122221..
..1122211.
....11211.
.....11...`);
draw(tunic,37,26,
`bccccc
bccccdcc
bbcccddcc
bbccddddcc
.bcccdddccc
.bbccdddcccc
..bccdddccccc
..bbccdddcccc
...bccdddccccc
...bbccdddcccc
....bbccdddccc
....abcccddccc
.....abbccccb
.....abbbcccb
......bcccccbb
......abbbbbab`);
draw(wraps,37,42,
`.......1233321
.......12332211
.......12222211
.......12333211
.......12332211
.......12222211
.......12333211
.......12333211
.......12222211
.......12333211
.......12222211
.......11222211
......112322211
......11222211
.......1122211
........11111.`);

// Wrap jacket with the wearer's left lapel crossing over the right.
draw(tunic,21,24,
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
draw(tunic,24,26,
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
draw(tunic,22,26,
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

// Shoulder and side seams cover both Classic shirt cuts.
draw(tunic,23,25,'cd..............cb');
draw(tunic,21,41,`b
b`);
draw(tunic,41,40,`bb
bb
bb
b
b
b
b
b
b
b
b`);
draw(tunic,22,48,`c
b
b`);
draw(tunic,21,53,`b
.b`);

// Wide sash and its two hanging ends on the wearer's left hip.
draw(tunic,22,50,
`.ABBBBBBBBBBBBBBBBA
BEEEEEEDDDDDDDDDDCBA
DDDEEEEEEEDDDCCCCCCB
CCCCCDDDDDDDCCCCBCBA
.CDDDDDDDCCCCCCCCCBA
.BCCCCCDDDDDDDCCCCBA
..BBBBBCCCCCCCCBBBA
.....AAAAAAAAAA`);
draw(tunic,35,52,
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
draw(hood,8,14,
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
draw(hood,22,7,
`.......333333
.....3444443332
....344433333322
...34433333333221
..3443333333322221
..3433333322222221
.BDEEEEEEDDDDDCCCCB
.CDDDDDDDDDDCCCBBBA
.CCCCCCCCCCCCBBBBAA
.21.............112
.21.............111
.21.....3432....111
.21..344333332..111
.221344433333322111
.221344333333222111
.221333333322222111
.121222222222211111
.112233333222211112
..1122222222111111
..2111111111111112
...22223333322221
....222222222111
.....1111111111`);
// Cowl sits above the overlapping jacket.
draw(hood,22,24,`11................11
11................11`);
draw(hood,23,24,
`..21..........122
.2321........11221
.33322111111122221
.23443333333222211
.22333444433222111
..122233333221111
...1122222221111
.....111111111`);


const dest = process.argv[2];
assert(dest, 'Pass the resolved art output directory');
const frames={0:parts};
for(let d=1;d<=4;d++) {
  frames[d*3]=idle(dest,d,false,draw);
  if(d<4) frames[d*3+15]=idle(dest,d,true,draw);
}
for(const key of Object.keys(frames)){
  const n=Number(key), reverse=n>=18, d=(reverse?n-15:n)/3;
  for(const phase of [1,2])frames[n+phase]=walk(dest,d,phase,reverse,frames[n],draw);
}
for(let phase=0;phase<3;phase++)frames[15+phase]=combat(dest,phase,frames[6]);
// NPCs apply a single tint. Export the same two dye-bearing layers with
// neutral trim, so the blue player dye key never appears as blue cloth.
for(const name of Object.keys(parts)){
  exportLayers(name,false);
  if(name==='hood'||name==='tunic')exportLayers(name,true);
}
function exportLayers(name,npc){
  for(const fighting of [false,true]) {
    const folder=join(dest,npc?'npc':'',name);
    mkdirSync(folder,{recursive:true});
    const slots=Object.keys(frames).filter(k=>fighting ? k>=15&&k<=17 : k<15 || k>=18&&name==='tunic');
    const size=fighting?84:64;
    for(const k of slots)assert.equal(frames[k][name].length,size*height);
    const raw=Buffer.from(slots.flatMap(k=>frames[k][name].flatMap(c=>{
      assert(c==='.' || c in palette, name+' frame '+k+' bad ink '+c);
      if(npc&&/[A-F]/.test(c)){
        const v=palette[c][0]-Number(c==='D'); // Match the player dye pass rounding.
        return [v,v,v,255];
      }
      return c==='.'?[0,0,0,0]:[...palette[c],255];
    })));
    const result=spawnSync('ffmpeg',['-v','error','-f','rawvideo','-pix_fmt','rgba','-s',size+'x102',
      '-i','-','-start_number','0','-threads','1','-y',join(folder,'layer-%02d.png')],{input:raw});
    if(result.status!==0) throw result.error||Error(result.stderr.toString());
    for(const [i,slot] of slots.entries()){
      const file=n=>join(folder,String(n).padStart(2,'0')+'.png');
      renameSync(join(folder,'layer-'+String(i).padStart(2,'0')+'.png'),file(slot));
    }
  }
}
