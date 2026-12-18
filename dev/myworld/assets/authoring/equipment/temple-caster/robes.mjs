// Native Classic equipment masks. Pixel coordinates are in the original
// body frame, including the wider fighting canvas. No composed actor is saved.
import {readFileSync,mkdirSync} from 'node:fs';
import {join} from 'node:path';
import {spawnSync} from 'node:child_process';
import assert from 'node:assert/strict';

const root=process.argv[2];
assert(root,'Expected art output folder containing the measured Classic bases');
const palette={
  '.':[0,0,0,0],
  // undercloth, shadow, boots, lacquered edging
  k:[15,14,21],n:[29,25,34],o:[44,38,46],p:[65,56,59],q:[94,83,79],
  // brass in shadow, mid-tone and highlights
  a:[86,45,18],b:[162,91,27],c:[222,156,54],d:[255,218,111],e:[255,242,182],
  f:[67,61,83],g:[110,100,121],j:[159,153,167],v:[199,196,198],w:[234,228,213],z:[254,248,229],
  r:[115,32,32],s:[194,51,30],t:[15,72,76],u:[27,175,166],i:[154,255,227],
};
[28,45,66,92,121,152,181,209,234,253].forEach((v,i)=>palette[i]=[v,v,v]);
for(const rgb of Object.values(palette))if(rgb.length===3)rgb.push(255);
// Classic's second mask tints the raised hands to the character's skin.
[159,196].forEach((v,i)=>palette['AB'[i]]=[255,v,v,255]);
const names=['cap','robe','hakama','sleeves','shoes'];
const ramp=(ink,x,l,r)=>ink[Math.floor(ink.length*(x-l)/(r-l+1))];
function frame(slot){
  const attack=slot>=15, phase=slot%3, d=attack?2:Math.floor(slot/3);
  const w=attack?84:64,H=102;
  const idx=(x,y)=>y*w+x;
  const layer=(part,body=0)=>{
    const folder=attack?'attack':phase?'step'+phase:'';
    const data=readFileSync(join(root,'ref',folder,(attack?phase:d)+'-'+body+'-'+part+'.txt'),'utf8').replaceAll('\n','');
    assert.equal(data.length,w*H);
    return data;
  };
  const heads=[layer(0),layer(0,1)],shirts=[layer(1),layer(1,1)],legs=layer(2);
  const [helm,body,skirt,arms,boots]=names.map(()=>Array(w*H).fill('.'));
  function put(dst,x,y,c){
    assert(x>=0&&x<w&&y>=0&&y<H&&palette[c],slot+' at '+x+','+y+' ink '+c);
    dst[idx(x,y)]=c;
  }
  function row(dst,y,l,r,ink){
    for(let x=l;x<=r;x++)put(dst,x,y,typeof ink==='string'?ramp(ink,x,l,r):ink(x,y,l,r));
  }
  function shape(dst,keys,ink){
    for(let i=1;i<keys.length;i++){
      const [u,l,r]=keys[i-1],[v,a,b]=keys[i];
      for(let y=u;y<=v;y++){
        const t=(y-u)/(v-u);
        row(dst,y,Math.round(l+(a-l)*t),Math.round(r+(b-r)*t),ink);
      }
    }
  }
  function stamp(dst,x,y,rows,flip=1){
    rows.forEach((s,j)=>[...s].forEach((c,i)=>{if(c!=='.')put(dst,x+flip*i,y+j,c)}));
  }
  const pick=(...values)=>values[d];
  const h=attack?[15,20,26][phase]:pick(32,30,30,30,32);
  const mid=attack?[15,19,23][phase]:pick(32,32,31,31,32);
  const half=attack?8:pick(12,11,9,11,12);
  const sway=attack?[0,-1,-2][phase]:[0,-1,1][phase];
  const round=Math.round;
  function cap(){
    // Lacquered court cap. In profile the pin disappears end-on.
    const shift=pick(0,-3,-4,-3,0);
    const p=h+shift;
    const reach=pick(0,10,14,10,0);
    // Folded tail of the cap, trailing behind the head.
    for(let y=1;y<=20;y++){
      const t=(y-1)/19;
      let x=p-round(reach*Math.sqrt(t))+round(sway*t);
      if(attack)x=Math.max(1,x);
      const span=d===2?1:2;
      for(let i=x-span;i<=x+span;i++){
        if(d<3 && (heads.some(a=>a[idx(i,y)]!=='.')||(!d&&y>6)))continue;
        put(helm,i,y,ramp(y===1||y===20?'k':y===16?'abcba':y===17?'k':'nofon',i,x-span,x+span));
      }
    }
    shape(helm,[[1,p-1,p+1],[3,p-3,p+2],[7,p-3,p+3],[10,p-2,p+3]],'kofponk');
    shape(helm,[[7,h-5,h+3],[9,h-7,h+6],[11,h-8,h+7],[13,h-8,h+7]],
      (x,y,l,r)=>y===13?'k':y===12?'n':ramp('knoffppooonnk',x,l,r));
    if(d===1||d===2)row(helm,13,h+4,h+7,'n');
    if(d!==2){
      const span=d===0||d===4?10:8;
      row(helm,7,p-span,p+span,'cbbaaaaaabc');
      for(const side of [-1,1])stamp(helm,p+span*side-1,6,['.c.','bdb','.a.']);
    }else stamp(helm,p-1,5,['.b.','bec','bca','.a.']);
    if(d<2)stamp(helm,h+(d?4:0)-1,9,['.c.','cdc','.b.']);
    if(d>=3){
      for(let y=7;y<=20;y++){
        let x=p-round(reach*Math.sqrt((y-1)/19))+round(sway*(y-1)/19);
        row(helm,y,x-2,x+2,y===16?'abcba':y===20?'kkk':'nopon');
      }
    }
  }

  function trousers(){
    // A gathered leg follows each trouser silhouette separately down to the ankle.
    for(let y=55;y<H;y++){
      const split=attack?round([10,13,16][phase]+Math.min(9,Math.max(0,y-62)*[.41,.34,.22][phase]))-1:
        pick(31,[33,32,31][phase],phase===2?round(34-Math.min(5,Math.max(0,y-73)*.48)):27,[30,30,28][phase],31);
      const near=attack?1:pick(0,0,phase===2?0:1,1,1);
      for(let side of [1-near,near]){
        const xs=[];
        for(let x=0;x<w;x++)if(Number(x>split)===side&&legs[idx(x,y)]!=='.')xs.push(x);
        if(!xs.length)continue;
        const left=xs[0],right=xs.at(-1);
        const ankle=attack?(side?92:89):pick([91,88],[91,88],[88,91],[88,91],[88,91])[side];
        const spread=Math.min(left,Math.max(0,Math.min(3,ankle-y)));
        const close=side===near||d===0||d===4;
        if(y<ankle+1){
          const silk=y===ankle?'fgjggf':y===ankle-1?'gjvvjgjg':y===ankle-2?'jvwwvjvjg':
            close?'gjvwwzwwvjvwwvjgff':'fgjvvwvjgvgjf';
          row(skirt,y,left-spread,right+spread,silk);
        }
        for(let x of xs){
          const i=idx(x,y);
          if(y>=ankle||(!attack&&/[yz]/.test(legs[i]))){
            boots[i]=(y===101||legs[i+w]==='.')?'k':ramp(close?'nopqpoonk':'noooonnnk',x,left,right);
          }else if(skirt[i]==='.')skirt[i]='g';
        }
      }
    }
  }
  function crest(x,y){
    stamp(body,x-3,y,['..aca..','.bcddb.','bc.t.cb','cdtiudb','bc.u.cb','.bcddb.','..aba..']);
  }
  function silk(){
    for(let y=23;y<64;y++)for(let x=0;x<w;x++){
      if(shirts.some(a=>a[idx(x,y)]!=='.'))body[idx(x,y)]='3';
    }
    const center=mid+pick(0,5,9,-5,0);
    // A round-necked overrobe flares from the sash, with a white inner hem.
    for(let y=25;y<=76;y++){
      const drape=Math.max(y-55,0);
      const span=half+round(drape*.25)+Math.max(0,round((y-29)*(48-y)/55));
      const x0=mid+round(sway*drape/16);
      for(let x=Math.max(0,x0-span);x<x0+span;x++){
        const edge=Math.min(x-(x0-span),x0+span-1-x);
        const hem=75-Math.max(0,2-edge)-round((x-x0)*sway/14);
        if(y>hem)continue;
        let col=ramp(drape?'1236554325787633568654245321':'1356788877766655432',x,x0-span,x0+span);
        if(y===hem)col='f';
        else if(y>=hem-2)col=edge<3?'j':'w';
        else if(y===hem-3||edge===0)col='0';
        else if(y===hem-5)col='b';
        else if(y===hem-6)col='c';
        else if(y===hem-4)col='2';
        if(attack&&x===0)col='1';
        put(body,x,y,col);
      }
    }
    // The folded collar and piping wrap into the shoulder seam.
    const neck=h+(attack?-1:0);
    for(let y=23;y<=33;y++){
      const width=y<=25?6:Math.min(12,6+y-25);
      for(let x=neck-width;x<neck+width;x++){
        const k=Math.abs(x-(neck+pick(0,3,5,3,0)));
        const dip=d<=1?Math.max(0,4-round(k*.55)):d===2?Math.max(0,2-round(k*.3)):0;
        const j=y-dip;
        if(j<23&&y>=25){put(body,x,y,'g');continue;}
        if(j<23||j>27)continue;
        put(body,x,y,['g','z','w','s','2'][j-23]);
      }
    }
    if(d!==2){
      for(let x=-8;x<=7;x++){
        const y=42+round(x*.25);
        put(body,center+x,y,'5');
        if(x<3)put(body,center+x,y+1,'6');
        put(body,center+x,48-Math.abs(round((x+2)*.36)),'5');
      }
      crest(center,36);
    }
    // Stone-plaque belt and pendant.
    for(let y=49;y<=55;y++){
      row(body,y,mid-half-1,mid+half,(x,y)=>{
        let rel=(x-center+32)%4;
        if(y===49||y===55)return '0';
        if(y===50||y===54)return 'n';
        if(rel===0)return 'k';
        if(rel===3)return 'g';
        return y===51?'w':'j';
      });
    }
    if(d<2)stamp(body,center-3,49,['.abcca.','bcdddcb','cdtutdc','bdtiudb','bctutcb','.abcba.','..aba..','..rsr..','...s...','..rsr..','..bcb..','..rsr..','..rsr..','..rsr..','..r.r..']);
    // White folded train hangs from the back of the belt, lifted above the heels.
    if(d>=2){
      const root=mid-pick(0,0,8,5,0);
      for(let y=55;y<=81;y++){
        const t=(y-55)/26;
        const x=root+round((sway-(attack?3:pick(0,0,6,5,0)))*t);
        const r=round((d===2?2:5)+t*2);
        row(body,y,Math.max(0,x-r),x+r,y===81?'f':y===78?'b':y===77?'c':y>78?'jvjg':'gjvwwvjvwvjgf');
      }
    }
  }
  // Rows describe both continuous edges of the sleeve, from the shoulder
  // to the lowest folded corner. An opening interrupts only the forward edge.
  // Each heading has two cloth keys beyond the standing pose. The shoulder
  // stays put, the raised wrist rolls, and the heavy lower edge swings free.
  let motion;
  function setSwing(trailing,leading){
    motion=attack||!phase?null:(phase===1?trailing:leading);
  }
  function moving(x,y){
    if(!motion)return [x,y];
    const [wrist,lift,hem,rise]=motion;
    const upper=Math.max(0,Math.min(1,(y-36)/10));
    const lower=Math.max(0,Math.min(1,(y-55)/29));
    return [x+round(wrist*upper*(1-lower)+hem*lower),y+round(lift*upper*(1-lower)+rise*lower)];
  }
  function wrist(x,y,rows,flip=1){
    const [a,b]=moving(x,y);
    stamp(arms,a,b,rows,flip);
  }
  function drape(keys,side,far=false){
    keys=keys.map(([y,l,r])=>{
      const [a,v]=moving(l,y);
      return [v,a,moving(r,y)[0]];
    });
    shape(arms,keys,(x,y,l,r)=>{
      const inside=side<0?x-l:r-x;
      const outside=side<0?r-x:x-l;
      if(inside===0||outside===0||y===keys.at(-1)[0])return '1';
      if(inside===1 && y>=53 && !far)return '3';
      return ramp(far?'23455544332':'24567777665544332',x,l,r);
    });
  }
  function fold(points,ink){
    points=points.map(([x,y])=>moving(x,y));
    for(let j=1;j<points.length;j++){
      const [a,b]=points[j-1], [c,d]=points[j];
      const steps=Math.max(Math.abs(a-c),Math.abs(b-d));
      for(let k=0;k<=steps;k++){
        const x=round(a+(c-a)*k/steps), y=round(b+(d-b)*k/steps);
        if(x>=0&&x<w&&arms[idx(x,y)]!=='.')put(arms,x,y,ink);
      }
    }
  }
  // One sleeve and the other in reflected screen coordinates.
  function facing(rear){
    for(const flip of [false,true]){
      const X=x=>flip?63-x:x;
      const near=flip!==rear;
      setSwing(near?[-1,-1,1,-2]:[-1,1,1,1], near?[0,1,-2,1]:[1,-1,-2,-2]);
      const y=50;
      const path=rear?
        [[26,19,22],[29,16,23],[36,13,22],[46,10,21],[57,6,20],[66,5,19],
         [73,6,16],[81,7,12],[84,8,10]]:
        [[26,19,22],[30,16,23],[37,14,22],[43,10,21],[y-2,8,23],[y+4,6,20],
         [64,4,18],[72,5,15],[79,6,11],[84,5,8],[85,6,7]];
      drape(path.map(([v,l,r])=>[v,flip?X(r):l,flip?X(l):r]),flip?-1:1);
      const F=(p,c)=>fold(p.map(([a,b])=>[X(a),b]),c);
      if(rear){
        F([[17,35],[17,42],[19,48],[20,50]],'4');
        F([[12,46],[14,54],[15,60],[14,69],[9,82]],'4');
        F([[18,52],[15,55],[11,63],[8,69]],'3');
        F([[18,56],[17,64],[14,73],[9,83]],'5');
        F([[18,54],[16,62],[13,71],[8,80]],'7');
        F([[8,58],[7,66],[8,73]],'6');
      }else{
        F([[15,37],[16,42],[19,46],[22,48]],'4');
        F([[10,46],[14,45],[18,46],[21,48]],'8');
        F([[10,54],[14,51],[18,49],[21,49]],'4');
        F([[9,57],[15,52],[18,51]],'7');
        F([[5,67],[11,60],[18,54]],'5');
        F([[7,79],[11,71],[14,62],[19,53]],'8');
        F([[6,83],[11,74],[15,62],[20,52]],'3');
        F([[7,83],[13,74],[17,63],[20,56]],'6');
        wrist(X(16),y-3,[
          '...1nk.....',
          '..nvg.BBB..',
          '.njwBBBBBB.',
          'ngvwBBBBBBA',
          'nfvgBBBBBBA',
          'nfgjBBBABBA',
          '.nfgBBAAAAA',
          '..nk.AAAAA.',
          '......AAA..'
        ],flip?-1:1);
      }
    }
  }
  function badge(x,y,narrow=false){
    stamp(arms,x-(narrow?1:2),y,narrow?['.c.','bdb','cuc','bcb','.a.']:['..c..','.cdc.','bducb','.bcb.','..a..']);
  }
  function diagonal(rear){
    if(!rear){
      // Far sleeve and curled hand are seen past the edge of the tunic.
      setSwing([-1,0,1,-1],[-1,1,-2,1]);
      drape([[26,40,42],[32,42,46],[41,42,49],[48,42,52],[56,43,54],
        [63,45,55],[72,47,55],[80,50,54],[82,51,53]],-1,true);
      fold([[51,49],[49,53],[50,65],[53,77]],'2');
      fold([[45,56],[47,60],[52,66]],'6');
      wrist(41,46,[
        '....BB.kn..',
        '..BBBBBvgn.',
        '.BBBBBBvwgn',
        '.ABBBBBBvjn',
        '.ABBBBBBvgn',
        '.AABBBBfgfn',
        '..AAAABnfn.',
        '...AAA.n...'
      ]);
      setSwing([1,-1,-1,1],[2,1,-3,-2]);
      drape([[26,20,23],[31,16,24],[38,13,25],[44,11,27],[49,9,31],
        [54,8,29],[64,7,26],[74,8,22],[82,10,16],[85,11,13]],1);
      badge(18,33,true);
      fold([[23,40],[24,44],[28,48]],'4');
      fold([[16,40],[18,45],[24,48],[28,48]],'5');
      fold([[17,45],[19,47],[26,49]],'8');
      fold([[10,60],[16,55],[23,51],[28,50]],'4');
      fold([[10,66],[17,57],[26,52]],'7');
      fold([[12,81],[18,73],[23,61],[27,53]],'4');
      fold([[12,83],[19,74],[24,62],[28,54]],'8');
      wrist(23,47,[
        '...nk.BBB..',
        '..ngvBBBBB.',
        '.ngwBBBBBBB',
        '.gjwBBBBBBA',
        '.ngvBBBBABA',
        '.nggBBBAAAA',
        '..nf.AAAAA.',
        '...nn.AAA..'
      ]);
    }else{
      setSwing([0,0,1,-1],[-1,0,2,1]);
      drape([[28,21,22],[35,16,20],[45,14,20],[55,12,19],[66,11,16],[77,12,15],[81,13,14]],1,true);
      fold([[18,44],[16,53],[14,64],[13,74]],'3');
      setSwing([1,-1,-1,1],[2,0,-2,-2]);
      drape([[26,37,40],[30,36,44],[37,36,47],[44,37,51],[49,37,55],[56,36,56],
        [65,36,56],[75,40,54],[82,44,52],[86,48,51]],-1);
      badge(44,33,true);
      fold([[41,37],[40,42],[41,50],[45,55]],'4');
      fold([[52,48],[47,50],[43,51],[38,54]],'4');
      fold([[53,49],[47,52],[44,57],[42,65],[44,76]],'7');
      fold([[55,51],[49,56],[45,64],[45,72],[49,83]],'4');
      fold([[50,84],[51,69],[55,56]],'6');
    }
  }
  function profile(){
    setSwing([2,-1,-1,-1],[4,1,-4,-3]);
    drape([[26,26,31],[30,23,33],[39,21,34],[43,20,36],[46,19,42],[51,18,43],
      [61,18,43],[71,19,44],[75,21,44],[78,22,42],[83,29,39],[85,35,38]],1);
    badge(28,33);
    fold([[25,39],[26,44],[30,47],[37,48]],'4');
    fold([[23,45],[29,49],[36,49]],'8');
    fold([[20,62],[24,56],[29,52],[38,50]],'4');
    fold([[19,67],[25,58],[33,53],[39,51]],'7');
    fold([[23,76],[23,67],[28,58],[37,52]],'5');
    fold([[25,78],[26,68],[30,60],[38,53]],'7');
    fold([[36,82],[34,71],[35,61],[40,52]],'4');
    fold([[38,83],[40,67],[41,54]],'7');
    wrist(37,46,[
      '..0nk.BBBB..',
      '..ngvBBBBBA.',
      '.ngwBBBBBBBA',
      '.ngwBBBBBBBA',
      '.ngvBBBBABBA',
      '.nfgBBAAAAAA',
      '..nk.AAAAAA.',
      '......AAA...'
    ]);
  }
  function sleeves(){
    if(attack){combat();return}
    if(d===0||d===4)facing(d===4);
    else if(d===2)profile();
    else diagonal(d===3);
  }
  // Guard, windup and strike use the same 8 x 8 Classic knuckle envelope.
  // Rotate the thumb and wrist inside it without scaling the fist.
  function fist(x,y,rows){
    const pixels=rows.flatMap((line,j)=>[...line].flatMap((c,i)=>c==='A'||c==='B'?[[i,j]]:[]));
    assert.equal(pixels.length,52,'Attack hand volume');
    for(const axis of [0,1]){
      const values=pixels.map(p=>p[axis]);
      assert.equal(Math.max(...values)-Math.min(...values)+1,8,'Attack hand extent');
    }
    stamp(arms,x,y,rows);
  }
  function combat(){
    // The hand moves first. The deep hem catches up as the arm extends.
    if(phase===0){
      drape([[32,18,20],[42,16,25],[49,17,27],[61,17,28],[76,21,26],[79,23,25]],-1,true);
      stamp(arms,22,44,[
        '..nk.BBBB..',
        '.ngvBBBBBA.',
        '.gjwBBBBBBA',
        '.gjwBBBBBBA',
        '.fgvBBBABBA',
        '.nfgBAAAAAA',
        '..nf.AAAAA.',
        '......AAA..'
      ]);
      drape([[26,12,17],[30,8,19],[37,6,21],[48,4,22],[62,4,21],
        [73,8,22],[79,13,21],[81,18,20]],1);
      badge(12,30);
      fold([[7,50],[10,45],[16,40]],'4');
      fold([[6,57],[11,46],[17,41]],'8');
      fold([[7,66],[10,54],[16,44]],'5');
      fold([[19,43],[15,58],[15,68],[18,78]],'4');
      fold([[20,45],[18,58],[19,73]],'7');
      fist(14,32,[
        '......BBBB.',
        '.....BBBBBA',
        '...BBBBBBBB',
        '...BBBBBBBA',
        '..nBBBBBAAA',
        '.ngBBBBAAAA',
        '.gjwBBAAAA.',
        '.fgnvBAAA..',
        '..nn.......'
      ]);
    }else if(phase===1){
      drape([[26,16,21],[29,13,22],[37,11,23],[39,9,32],[46,7,34],
        [61,7,32],[73,11,29],[81,18,26],[84,22,24]],1);
      badge(17,32);
      fold([[14,39],[22,41],[29,39]],'4');
      fold([[9,54],[17,47],[29,41]],'8');
      fold([[8,61],[17,50],[29,42]],'4');
      fold([[11,68],[16,56],[24,47],[30,43]],'6');
      fold([[24,81],[23,70],[25,55],[30,44]],'4');
      fold([[26,77],[28,60],[32,47]],'7');
      fist(28,34,[
        '.....BBBB...',
        '....BBBBBBA.',
        '....BBBBBBBB',
        '...nBBBBBBBB',
        '..ngBBBBBBBA',
        '.ngwBBBAABAA',
        '.fgwvvAAAAAA',
        '..fnvvvAAA..',
        '...n........'
      ]);
    }else{
      drape([[26,20,25],[30,17,27],[36,15,29],[39,14,34],[40,13,40],[46,12,41],
        [60,12,38],[71,15,33],[78,21,30],[82,25,28]],1);
      badge(22,32);
      fold([[17,37],[24,41],[37,42]],'4');
      fold([[14,51],[23,45],[38,43]],'8');
      fold([[14,56],[23,49],[38,44]],'4');
      fold([[15,69],[21,55],[30,49],[38,45]],'7');
      fold([[26,80],[27,68],[31,56],[39,46]],'4');
      fold([[29,77],[34,60],[40,47]],'6');
      fist(37,39,[
        '.nng..BBBB..',
        '.ngwBBBBBBA.',
        'ngvwwBBBBBBB',
        'ngvwBBBBBBBB',
        'ngvwBABBBBBA',
        'nfjvvAABBBBA',
        'nngnAAAAAAA.',
        '......AAAA..'
      ]);
    }
  }
  cap();trousers();silk();sleeves();
  // Restore the stock bare arms under the drape when it is unequipped.
  for(let y=32;y<=63;y++)for(let x=0;x<w;x++){
    const i=idx(x,y);
    if(arms[i]!=='.' && shirts.every(s=>s[i]==='s'))body[i]='.';
  }
  return [helm,body,skirt,arms,boots];
}
const poses=Array.from({length:18},(_,n)=>frame(n));
for(const [part,name] of names.entries()){
  const folder=join(root,name);
  mkdirSync(folder,{recursive:true});
  for(const [start,end,width] of [[0,15,64],[15,18,84]]){
    const raw=Buffer.from(poses.slice(start,end).flatMap(layers=>layers[part].flatMap(c=>palette[c])));
    assert.equal(raw.length,(end-start)*width*102*4);
    const proc=spawnSync('ffmpeg',['-v','error','-f','rawvideo','-pix_fmt','rgba','-s',width+'x102',
      '-i','-','-start_number',String(start),'-threads','1','-y',join(folder,'%02d.png')],{input:raw});
    if(proc.status)throw Error(proc.stderr.toString());
  }
}
