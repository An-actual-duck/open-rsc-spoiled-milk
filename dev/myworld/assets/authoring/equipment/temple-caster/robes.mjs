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
const names=['cap','robe','hakama','cuffs','shoes'];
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
      if(shirts.some(a=>a[idx(x,y)]!=='.'))body[idx(x,y)]='1';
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
  function sleeve(limb,far=false){
    // Keep the outer corner of the sleeve hanging while the hand swings.
    const [x0,x1,tip,end]=limb;
    const outer=end+Math.sign(end-x1)*(far?1:2);
    const span=far?5:7;
    const side=Math.sign(outer-x1);
    const start=tip-6;
    const low=tip+(far?9:14);
    for(let y=26;y<=low;y++){
      const t=Math.min(1,(y-26)/(start-26));
      const core=round(x0+(x1-x0)*t*t);
      const radius=round(3+Math.min(4,t*10)+t*2);
      const a=round(x0+(outer-x0)*Math.sqrt(Math.min(1,(y-26)/(low-26))));
      let b=core-side*Math.min(radius,span);
      if(y>start)b=round((x1-side*span)+(outer-side*5-(x1-side*span))*Math.pow((y-start)/(low-start),1.7));
      const l=Math.min(a,b),r=Math.max(a,b);
      row(body,y,l,r,(x,y,l,r)=>{
        if(y===low||x===a||x===b)return '1';
        const edge=Math.abs(x-a);
        if(y>=tip-1&&edge===2)return 'b';
        if(y>=tip-1&&edge===3)return '4';
        if(y>start&&Math.abs(x-b)<3)return '2';
        return ramp(far?'134443221':'135787654435532',x,l,r);
      });
    }
    // Each wrist has a small white inner sleeve with a vermilion lining.
    for(let y=start;y<=tip;y++){
      const r=tip-y<2?4:5;
      row(arms,y,x1-r,x1+r,['134565321','bcddcba','2334321','rsssr','gjwwvvg','jvzzwwj','gjvjjg'][y-start]);
    }
  }
  function sleeveBadge(x,y){
    stamp(body,x-2,y,['..c..','.cdc.','bducb','.bcb.','..a..']);
  }
  function sleeves(){
    if(attack){
      const x=mid;
      shape(body,[[26,x-4,x],[30,x-8,x+3],[41,x-8,x+4],[55,x-10,x+3],[62,x-9,x-5]],'13578765432431');
      if(!phase){
        shape(body,[[33,17,18],[38,12,21],[44,8,21],[48,8,19],[59,5,10],[63,5,6]],'246765431');
        stamp(arms,12,36,['...bg....','..bggj...','.bgjzwj..','bgjzwjg..','.gjvjjgg.','..gjvzzjg','....gjvwj','......gjj']);
        row(arms,46,22,27,'gjwwvj');
        row(arms,45,22,27,'rsssr');
      }else{
        const end=phase===1?32:40,upper=phase===1?36:39;
        shape(body,[[upper,x+4,end],[42,x-4,end+1],[47,x-5,end],[55,x-7,end-4],[63,x-7,x-5]],'24677654344321');
        for(let y=upper;y<upper+9;y++){
          const p=end-(phase===1?round((y-upper)*.45):0);
          row(arms,y,p-3,p+1,'csjwv');
        }
      }
      for(let y=32;y<=53;y++)for(let x=0;x<w;x++){
        if(shirts.every(s=>s[idx(x,y)]==='s')&&x>=(phase?[0,32,41][phase]:y<40?17:23)){
          arms[idx(x,y)]='.';body[idx(x,y)]='.';
        }
      }
      sleeveBadge(x-2,30+phase);
      return;
    }
    const left=[
      [[21,17,56,7],[21,16,56,6],[21,16,54,7]],
      [[22,19,56,10],[22,22,57,11],[22,25,56,12]],
      [[29,29,55,17],[29,34,56,18],[29,37,54,19]],
      [[23,18,50,12],[23,18,50,12],[23,17,52,10]],
      [[21,16,54,7],[21,16,56,6],[21,17,56,7]]
    ][d][phase];
    const right=[
      [[42,47,54,56],[42,47,56,57],[42,46,56,56]],
      [[40,49,54,54],[40,46,54,52],[40,44,54,51]],
      [[35,40,51,44],[35,38,50,43],[35,36,50,41]],
      [[41,45,55,55],[41,47,55,56],[41,49,54,57]],
      [[42,46,56,56],[42,47,56,57],[42,47,54,56]]
    ][d][phase];
    if(d===2||d===1||d===3){
      const original=body.slice();
      sleeve(d===3?left:right,true);
      for(let i=0;i<w*H;i++)if(original[i]!=='.'&&(d===2|| (d===1?i%w<42:i%w>=20))){
        body[i]=original[i];arms[i]='.';
      }
      sleeve(d===3?right:left);
      // The outer sleeve turns into view, foreshortened on the diagonals.
      if(d===2)sleeveBadge(28+phase,34);
      else stamp(body,d===1?17:44,34,['.c.','bdb','cuc','bcb','.a.']);
    }else{
      sleeve(left);
      sleeve(right);
    }
    for(let y=50;y<=63;y++)for(let x=0;x<w;x++){
      const i=idx(x,y);
      if(!shirts.every(s=>s[i]==='s'))continue;
      for(const [shoulder,hand,tip] of [left,right]){
        if(y<=tip||Math.abs(x-hand)>6)continue;
        if(d===2&&(hand===right[1]||x<hand-4))continue;
        if(d===3&&hand===left[1])continue;
        if(d===1&&x>29&&x<42)continue;
        body[i]='.';arms[i]='.';
      }
    }
  }
  cap();trousers();silk();sleeves();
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
