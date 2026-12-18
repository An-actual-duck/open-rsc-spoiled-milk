// The base actor is sampled only for coverage. All clothing and shading is native
// pixel art. The client mirrors 1, 2 and 3. Pre-register the far-side knots and
// crossing lapels at 18, 21, 24 so the sash stays on the wearer's left.
import { readFileSync } from 'node:fs';
import { join } from 'node:path';

export function idle(folder, d, reverse, draw) {
  const blank=()=>Array(64*102).fill('.');
  const hood=blank(), tunic=blank(), trousers=blank(), wraps=blank(), boots=blank();
  const parts={hood,tunic,trousers,wraps,boots};
  const index=(x,y)=>64*y+x;
  const body=(part,sex)=>readFileSync(join(folder,'ref',d+'-'+sex+'-'+part+'.txt'),'utf8').replaceAll('\n','');
  const shirt=body(1,0), blouse=body(1,1), legs=body(2,0);
  const heads=[body(0,0),body(0,1)];
  function strip(dst,y,l,r,c) {
    for(let x=l;x<=r;x++) dst[index(x,y)]=typeof c==='string'?c:c(x,y);
  }
  // Hand-keyed left and right contours, inclusive.
  function shape(dst,rows,shade) {
    for(let i=1;i<rows.length;i++){
      const [a,l0,r0]=rows[i-1],[b,l1,r1]=rows[i];
      for(let y=a;y<=b;y++) {
        const p=(y-a)/(b-a);
        const l=Math.round(l0+(l1-l0)*p), r=Math.round(r0+(r1-r0)*p);
        strip(dst,y,l,r,(x,y)=>typeof shade==='string'?shade:shade(x,y,l,r));
      }
    }
  }
  const ramp=(colors,t)=>colors[Math.max(0,Math.min(colors.length-1,Math.floor(t*colors.length)))];
  const grad=(c,x,l,r)=>ramp(c,(x-l)/(r-l+1));
  const pick=(a,b,c,e)=>[null,a,b,c,e][d];

  // Head. The window is open to the unmodified eyes on each visible face.
  const cx=pick(30,30,30,32);
  shape(hood,[[7,cx-3,cx+3],[8,cx-5,cx+5],[10,cx-7,cx+7],
    [13,cx-8,cx+8],[18,cx-9,cx+8],[23,cx-9,cx+8],[26,cx-8,cx+6],[28,cx-4,cx+4]],
    (x,y,l,r)=>grad(y<12?'34443333221':y<21?'23333332221':'12222211111',x,l,r));
  if(d===1) {
    draw(hood,27,15,`211111111112
21.........1
21.........1
21..........
221....34332
122344433322
223333332221
22222221111
12233322211
1122222111
.11111111`);
    for(let y=16;y<=18;y++)strip(hood,y,29,37,'.');
    strip(hood,18,35,38,'3');
    strip(hood,19,37,38,'2');
    strip(hood,20,37,38,'2');
    strip(hood,21,37,38,'1');
  } else if(d===2) {
    draw(hood,30,15,`111111112
21.....12
21.....22
213334332
223333322
12222221
11233221
.122111`);
    strip(hood,16,31,36,'.');
    strip(hood,17,31,36,'.');
    strip(hood,18,32,33,'.');
  } else {
    // Deep fold behind the jaw. No eyes seen past the far side of the head.
    shape(hood,[[16,cx-7,cx-2],[20,cx-6,cx+1],[23,cx-4,cx+4]],'3');
    shape(hood,[[20,cx-8,cx-8],[24,cx-6,cx+5],[26,cx-4,cx+4]],'2');
    if(d===3) draw(hood,36,15,`112
.12
.12
122
12`);
  }
  // Draped collar and rear hem cover both native hair lengths.
  shape(hood,[[23,cx-8,cx+6],[25,cx-10,cx+8],[27,cx-10,cx+9],
    [29,cx-8,cx+8],[31,cx-5,cx+5]],
    (x,y,l,r)=>grad(['122221','2222211','33332211','23443332211','23333322111','122222111','11222111','111111','111'][y-23],x,l,r));
  for(let y=9;y<=30;y++){
    for(const sex of [0,1]) {
      const head=heads[sex];
      for(let x=17;x<=43;x++){
        const i=index(x,y);
        if(hood[i]==='.' && head[i]!=='.' && (d>2 || y>19 || y<16 || x<29)) hood[i]='1';
      }
    }
  }
  // Rank band curves down at the knot on the rear of the skull.
  for(let x=cx-9;x<=cx+8;x++){
    const y=13+Number(x<cx-5)-Number(d<4&&x>=cx+5);
    const ink=x<cx-6?'CCB':x<cx+1?'EDC':x<cx+6?'DDC':'CCB';
    for(let i=0;i<3;i++) hood[index(x,y+i)]=ink[i];
  }
  const knot=pick(21,21,25,31);
  if(d===4){
    draw(hood,knot-1,14,`BCCBB
BDEDC
BCDCB
ACCCB
BDCBCB
CDCBCCB
CDC.ACDB
DCB..BCDDB
CCB...BCDCCB
BCB....ABBCCB
ABB.......ABB
.BB`);
    draw(hood,25,18,`.....BCD
.....CDC
....BCDC
...BCDCB
...CDCB
..BCDC
.BCDC
BCCB
BA`);
  } else {
    draw(hood,knot-14,14,`.............BBCBB
............BCDDDC
.....CDDDCCCDDDDCC
..BCDCCCDDDDDCBCBA
.BCB....ABCCCBCBA
.B........BCDCBA
.........BCDCBA
.........CDCBA
........BCDCB
.......BCCCB
......BCCBA
......BA`);
  }

  // Boot soles, insteps and layered calf bindings. Split each leg on its
  // own centerline, including the crossed silhouette of the profile.
  const boundary=(y)=>pick(33+Math.floor((y-65)*0.16),y>79?30:27+Math.floor((y-65)*0.23),
    31,31);
  function split(x,y){return x<=boundary(y)?0:1;}
  const ankle=pick([92,88],[88,92],[89,91],[92,87]);
  const knee=pick([77,74],[74,77],[75,77],[77,74]);
  for(let y=56;y<=101;y++) {
    for(const side of [0,1]){
      const xs=[];
      for(let x=12;x<=50;x++)if(legs[index(x,y)]!=='.' && split(x,y)===side) xs.push(x);
      if(!xs.length)continue;
      const a=ankle[side], k=knee[side], l=xs[0], r=xs.at(-1);
      if(y>=k-1) {
        const sole=pick([99,96],[97,99],[99,99],[100,96])[side];
        for(const x of xs){
          const t=(x-l)/(r-l+1);
          const band=y-k;
          const dark=side===pick(1,0,0,1);
          let c;
          if(y>=a) {
            c=ramp(dark?'1112222111':'1233322211',t);
            if(y===a||y>=sole-1)c=y===sole?'0':'1';
            else if(y>=a+3&&y<sole-1&&x===r-3)c='1';
          } else {
            const ridge=(band+Math.round(t*(band%6<3?-1:1))+12)%3;
            c=grad((dark?['11222211','12333321','12232211']:['22222211','234443321','233333321'])[ridge],x,l,r);
          }
          boots[index(x,y)]=c;
          if(y<a) trousers[index(x,y)]=c;
        }
      }
      if(y>=k)continue;
      const roomy=y>=61&&y<k-1?1:0;
      const lo=side===0?l-roomy:l,hi=side===1?r+roomy:r;
      const near=side===pick(0,1,1,0);
      strip(trousers,y,lo,hi,(x,y)=>{
        let t=(x-lo)/(hi-lo+1);
        if(y<64)return grad('bcccbba',x,lo,hi);
        if(y===k-1)return 'b';
        if(y===k-2)return grad('bccccbb',x,lo,hi);
        if(y>=k-6 && (y+Math.floor(4*t))%6<2)t+=0.22;
        return ramp(near?'cddddccccbb':'abbcccccbb',t);
      });
    }
  }

  // Tunic hem, torso planes, sleeves and the crossing lapel.
  const torso = pick(
    [[25,23,38],[29,19,41],[36,20,42],[44,23,41],[51,22,42],[57,22,43],[61,22,43],[63,23,40]],
    [[24,25,34],[29,22,37],[35,22,38],[47,24,37],[55,24,38],[62,24,37],[64,26,36]],
    [[25,21,39],[30,17,44],[38,19,41],[47,21,40],[55,20,41],[62,20,42],[64,21,40]],
    [[25,23,40],[31,17,46],[38,20,43],[42,22,41],[51,22,41],[58,20,43],[63,21,42]]);
  shape(tunic,torso,(x,y,l,r)=>{
    let t=(x-l)/(r-l+1);
    let c=ramp(d===2?'bcccddccbb':d>2?'bcddddddccccbbb':'bccddddcccccbbb',t);
    if(y===torso.at(-1)[0])return 'b';
    if(y<35&&t>0.2&&t<0.8)c='c';
    if(y>36&&y<51) {
      const crease=y+Math.floor(t*5);
      if(crease===45||crease===46)c=t<0.25?'c':'b';
      if(crease===47&&t>0.28&&t<0.64)c='d';
      if(t>0.74 && crease>=51)c='b';
    }
    return c;
  });
  if(d===1){
    for(let i=0;i<20;i++){
      const x=reverse?26+Math.round(i*0.72):39-Math.round(i*.77);
      strip(tunic,i+30,x-2,x+2,(u)=>'cedc1'[u-x+2]);
      if(i<8){
        const p=reverse?38-Math.round(i*.78):28+Math.round(i*.8);
        strip(tunic,i+30,p-1,p+1,(u)=>'1cd'[u-p+1]);
      }
    }
  }
  if(d===2){
    for(let i=0;i<17;i++) {
      const x=reverse?32+Math.round(i*.35):37-Math.round(i*.32);
      strip(tunic,30+i,x-2,Math.min(37,x+1),u=>'cdcb'[u-x+2]);
    }
  }
  const sleeves=pick(
    [[[26,23,24],[28,17,26],[32,14,25],[36,14,24],[40,14,22],[42,14,21]],
     [[26,37,40],[30,39,43],[33,40,44],[36,41,43],[39,42,44]]],
    [[[25,26,29],[28,22,32],[33,22,33],[36,23,32],[39,24,31]],
     [[32,36,36],[35,36,38],[39,37,39]]],
    [[[25,20,24],[29,16,22],[33,15,20],[37,16,19],[40,17,19]],
     [[26,36,39],[30,37,45],[34,39,47],[38,40,47],[41,41,47]]],
    [[[26,21,26],[29,17,25],[33,14,23],[36,13,22],[41,13,20]],
     [[26,37,42],[29,38,46],[33,40,49],[36,41,50],[41,43,50]]]);
  sleeves.forEach((rows,side)=>shape(tunic,rows,(x,y,l,r)=>{
    const t=(x-l)/(r-l+1);
    const end=rows.at(-1)[0];
    if(y===end)return 'b';
    if(y===end-1)return 'c';
    if(y===end-2)return grad('ccdddccb',x,l,r);
    if(y===end-3)return 'b';
    return ramp(side===0?'ddeeddccbb':'bccdddddcc',t+(y<31?-0.1:0));
  }));

  // Belt follows the perspective of the native hip line.
  const [wa,wb,ya,yb]=pick([22,42,52,49],[24,37,51,51],[20,41,49,52],[21,42,51,51]);
  for(let x=wa;x<=wb;x++){
    const t=(x-wa)/(wb-wa);
    const y=Math.round(ya+(yb-ya)*t+Math.sin(t*Math.PI));
    const band=t<.1?'ACBCBA':t<.5?'BEDCDB':t<.8?'BDDCCB':'ACCCBA';
    for(let j=0;j<6;j++)tunic[index(x,y+j)]=band[j];
  }
  const [kx,ky,sign]=pick(reverse?[25,53,-1]:[41,50,1],
    reverse?[35,52,1]:[0,0,1], reverse?[39,52,1]:[20,50,-1],[23,52,-1]);
  if(kx){
    const knot=['.BCDC.','ADEEDB','ACCDCA','.ACDCB','.ACDCCB','.ACDCBCB','.ACDCBCB',
      'ACDC.BCCB','ACDC..BCB','ACDC...BA','CDC','CDC','CCB','CB','B'];
    knot.forEach((row,y)=>[...row].forEach((v,x)=>{
      if(v!=='.')tunic[index(kx+sign*(x-2),ky+y)]=v;
    }));
  }

  const arms=pick(
    [[[42,14,21],[47,14,21],[52,15,21],[55,16,23],[59,17,22],[60,18,20]],
      [[40,42,43],[44,42,44],[47,42,46],[49,43,49],[52,44,52],[56,47,52],[57,48,51]]],
    [[[39,24,31],[44,25,32],[50,25,32],[55,26,33],[58,27,32],[59,28,31]],
      [[40,37,38],[45,37,39],[48,38,41],[52,38,42],[53,39,41]]],
    [[[40,17,19],[45,19,20],[52,20,20]],
      [[41,41,47],[47,41,48],[52,41,48],[56,42,48],[59,44,47]]],
    [[[41,13,19],[47,12,18],[51,12,18],[55,13,19],[57,14,17]],
      [[41,44,50],[47,45,51],[51,45,51],[55,44,50],[59,43,49],[60,45,48]]]);
  arms.forEach((rows,side)=>shape(wraps,rows,(x,y,l,r)=>{
    const t=(x-l)/(r-l+1), pos=y-rows[0][0], end=rows.at(-1)[0];
    if(y>=end-5)return ramp('112332211',t);
    return grad((side===0?['24443321','23333321','22222211']:['1233321','1223321','1222221'])
      [(pos+Math.floor(t*1.35))%3],x,l,r);
  }));
  // Underlapping cloth covers the native outlines for both shirt shapes.
  for(let y=24;y<61;y++)for(let x=10;x<=54;x++){
    const p=index(x,y);
    if(shirt[p]==='.'&&blouse[p]==='.')continue;
    if(tunic[p]!=='.'||wraps[p]!=='.')continue;
    if(y>=57&&(x<=22||x>=43||d===2))continue;
    if(y>=53&&d===2&&x>=38)continue;
    if(y>=40&&(x<wa||x>wb||d===2&&x>24&&x<32))wraps[p]='1';
    else tunic[p]=x<28?'c':'b';
  }
  // Cut around the native arms so a bare hand or an unrelated glove can
  // overlap the jacket naturally. Preserve the two exposed fingertips.
  if(d===1){
    for(let y=42;y<64;y++)for(let x=12;x<=54;x++){
      if((x<=24 || x>=43) && shirt[index(x,y)]==='s' && blouse[index(x,y)]==='s')
        tunic[index(x,y)]='.';
    }
    draw(wraps,23,54,`1
11
11`);
    draw(wraps,42,50,`11
.11
.11
..11
...11`);
    draw(tunic,26,58,`ccdddddcc
cddddccc
ddddcccc
ccccccc
bbbbbb`);
  }
  if(d===2){
    for(let y=39;y<=61;y++)for(let x=23;x<=43;x++){
      if(shirt[index(x,y)]==='s'&&blouse[index(x,y)]==='s'&&(x<35||x>37))
        tunic[index(x,y)]='.';
    }
    strip(wraps,54,34,34,"1");
    strip(wraps,53,39,40,'.');
    strip(wraps,52,39,40,'.');
    draw(tunic,24,29,`..deee
.deeeed
deeeddc
deeddcc
dddcccb
ccccbbb
bbbbbb`);
  }
  if(d===3||d===4){
    const dx=d===3?-1:0;
    draw(tunic,22+dx,31,`..bbbbaaaaaaabbb
..ccbbbbbbbbbbbc
.cdddccbbbbbbcccc
cdddddccbbccccccc
dddeddcccccccccbb
ddeddcccccccccbb
deddccccccccbb
dddccccccbbb
ddccccccbb
dccccbbb
cccbbb`);
    draw(tunic,23+dx,45,`..ccdddddddccc
.cdddddddddccc
cddddddccccbbb
cccccccbbbb
ccbbbbb`);
    if(d===3){
      draw(tunic,42,57,`b
b`);
      draw(tunic,42,30,`dc
ddc
ddcc
cddcc
ccdcc
bcccb`);
    }
  }
  // Keep the sash under the glove even when the hand is toward the viewer.
  if(d===3&&reverse) for(let y=54;y<=64;y++)strip(tunic,y,43,46,'.');
  // The first two headings expose the eye opening from different angles.
  if(d===1) draw(hood,27,15,`11
11
11
11
122`);
  if(d===2) draw(hood,30,18,`122
2223
2333`);
  return parts;
}
