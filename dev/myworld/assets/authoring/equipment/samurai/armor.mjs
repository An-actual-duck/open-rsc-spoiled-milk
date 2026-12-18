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
  // woven lacing
  r:[76,20,19],s:[152,38,21],t:[213,67,34],u:[247,117,52],
};
[22,34,49,68,88,112,137,164,195,229].forEach((v,i)=>palette[i]=[v,v,v]);
for(const rgb of Object.values(palette))if(rgb.length===3)rgb.push(255);
const names=['kabuto','cuirass','tassets','bracers','greaves'];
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
  const offset=attack?[0,5,11][phase]:0;
  function helmet(){
    // Shikoro flares away from the neck. The front cheek guards end
    // beside the mask, under the visor. Keep the native eyes open.
    for(let y=7;y<=30;y++)for(let x=0;x<w;x++){
      if(heads.some(head=>head[idx(x,y)]!=='.'))put(helm,x,y,'n');
    }
    for(let y=14;y<=28;y++){
      const flare=Math.floor((y-14)/3);
      const l=h-10-flare,r=h+pick(9,8,5,8,9)+flare;
      const band=(y-14)%4;
      row(helm,y,l,r,(x,y,l,r)=>{
        if(x===l||x===r||band===3)return 'k';
        if(band===0)return ramp('24566544321',x,l,r);
        if(band===2&&(x===l+3||x===r-3||(d>=3&&(x-h)%7===0)))return 't';
        return ramp('1244333221',x,l,r);
      });
    }
    // Kabuto bowl, iron ribs and raised brass crown.
    shape(helm,[[4,h-3,h+2],[6,h-7,h+6],[10,h-10,h+9],[14,h-11,h+10]],(x,y,l,r)=>{
      const skin=ramp('01356765433210',x,l,r);
      const rib=(x-h+pick(0,-4,-8,-4,0))%(y<8?4:6);
      if(y>5&&rib===0)return '2';
      if(y>6&&rib===-1&&x>l+1)return '7';
      return skin;
    });
    stamp(helm,h-3,3,['.bcdda','acbbba']);
    row(helm,13,h-11,h+10,'124554333221');
    row(helm,14,h-11,h+10,'0');
    if(d<3){
      const l=attack?offset+15:pick(26,29,31), r=attack?offset+20:pick(37,37,36);
      const f=pick(32,35,h+7);
      for(let y=16;y<=18;y++){
        row(helm,y,l-1,r+1,'k');
        row(helm,y,l,r,'.');
      }
      // A ridged half mask below the eyes. Keep the sides of the
      // helmet distinct from the mouth and the tiny paired gold tusks.
      const reach=pick(7,5,3);
      shape(helm,[[19,l-1,r+1],[22,l-1,r+1],[25,l,r],[27,l+2,r-1]],
        (x,y,l,r)=>ramp(y===19?'nqpokon':y===23?'nkkkkn':y===25?'npooon':'koppoonnk',x,l,r));
      if(d!==2)stamp(helm,f-2,19,['.poq.','opqpn','.onn.','nkkkn','nooon']);
      else stamp(helm,h+7,19,['pqn','opqn','nno','kkk','oo']);
      stamp(helm,f-reach+2,21,['c.','dc','.b']);
      if(d===0)stamp(helm,f+reach-3,21,['.b','ca','a.']);
      if(d===2)for(let y=21;y<29;y++)row(helm,y,h+10,h+13,'.');
      // Flanged visor and ear plates.
      const edge=pick(h+12,h+13,h+14);
      row(helm,14,h-10,edge,'12234577765421');
      row(helm,15,h-9,edge,'nkkkkkkkkkkkn');
      stamp(helm,l-5,14,['a321k','b76an','cdcbn','bca1n','a31kn','21k']);
      if(!d)stamp(helm,r+5,14,['a321k','b76an','cdcbn','bca1n','a31kn','21k'],-1);
    }
    // Tapered forked crest. Turn the far prong edge-on through profile.
    function antler(x,sign,length,rise,lit){
      for(let j=0;j<=rise;j++){
        const t=j/rise;
        const dx=Math.round(length*(1-(1-t)**1.85));
        const next=Math.round(length*(1-(1-Math.min(1,(j+1)/rise))**1.85));
        const width=j>rise-2?1:j>rise-5?2:3;
        for(let v=dx-width+1;v<=next;v++){
          const c=v===next?(lit?'d':'c'):v<=dx-width+1?'b':lit?'c':'b';
          put(helm,x+v*sign,12-j,c);
        }
      }
    }
    if(d<2){
      const f=h+(d?5:0);
      antler(f-1,-1,d?13:12,11,true);
      antler(f,1,d?8:11,11,false);
      stamp(helm,f-3,9,['...d...','..dec..','.cddcb.','bcdbacb','.bcabb.','..bab..','...a...']);
    }else if(d===2){
      antler(h+10,1,5,11,true);
      stamp(helm,h+8,10,['.bdc','acda','bccb','aba']);
    }else if(d===3){
      stamp(helm,h+9,1,['....c','...bc','...ca','..bca','.bcb','.bc','ab']);
    }else{
      for(const sign of [-1,1])stamp(helm,h+sign*12,1,['d','cb','cb','.cb','.cb','..cb','..cba','...cba','....ba'],-sign);
    }
    if(d>=3)stamp(helm,h+(d===3?-6:-2),14,['.ab.','bdda','acca','rsr.','strs','s.rs','r..s']);
  }

  const mid=attack?[15,19,23][phase]:pick(32,32,31,31,32);
  const half=attack?8:pick(12,11,9,11,12);
  const waist=attack?[15,19,23][phase]:pick(32,32,31,31,32);
  // Register the upper plates to the chest and to the two independent shoulders.
  const shoulderEdge=attack?36:41;
  function cuirass(){
    for(let y=23;y<=60;y++)for(let x=0;x<w;x++){
      const i=idx(x,y);
      if(shirts.some(s=>s[i]!=='.'&&s[i]!=='s'))body[i]='n';
    }
    const left=Math.max(0,mid-half), right=mid+half-1;
    shape(body,[[24,mid-6,mid+5],[30,left,right],[39,left-1,right+1],[50,left+1,right-1],[60,left+1,right-1]],
      (x,y,l,r)=>{
        const band=(y+Math.floor(Math.abs(x-mid)/7))%4;
        if(y<30)return 'n';
        if(y<41)return ramp('134567655443221',x,l,r);
        if(band===0)return ramp('34566544332',x,l,r);
        if(band===3)return '1';
        // The upper torso seam sits under the shoulder plates. Don't let a
        // single stitch peek through the armpit on the widest step.
        if(y>shoulderEdge&&band===2&&(x-l===3||r-x===3))return 's';
        return ramp('12344433321',x,l,r);
      });
    const f=mid+pick(0,4,7,-4,0);
    if(d!==2){
      for(const sign of [-1,1]){
        const x=f+sign*6;
        stamp(body,x,29,['bc','da','aa','sr','tr','sr','rr'],sign);
      }
      if(d<2)stamp(body,f-4,32,['....b....','...cdc...','..cdabc..','.cdacabc.','bcacaacab','.bcaaacb.','..bcbcb..','...bab...','....a....']);
      else stamp(body,f-4,31,['..stsr...','stssssrsr','rsrscrrsr','.rrtssrr.','..sr.r...','.sr..sr..','.r...rr..']);
    }
    // Braided waist cord with a brass clasp.
    for(let j=0;j<6;j++)row(body,52+j,left,right,['n','rssstsssr','stustsstr','rssssrrr','rrrrr','k'][j]);
    if(d<2)stamp(body,f-2,53,['bcdda','cdabc','bcaab','abbbn']);
    if(d===2)stamp(body,left,52,['nab','cba','bca','baa']);
    const shoulders=attack?[[[11,27,5],[16,26,6],[21,26,6]][phase]]:
      pick([[16,28,6],[47,28,6]],[[18,27,7],[43,28,4]],[[29,27,8]],[[18,28,4],[43,27,7]],[[16,28,6],[47,28,6]]);
    for(const [cx,top,size] of shoulders){
      const sign=cx<mid?-1:1;
      const swing=attack?[0,1,2][phase]:[0,1,-1][phase]*sign;
      for(let y=top;y<=shoulderEdge;y++){
        const j=y-top;
        const center=cx+Math.round((swing+sign)*j/14);
        const ext=size+(j>=8?1:0)-Math.max(0,3-j);
        row(body,y,center-ext,center+ext,(x,y,l,r)=>{
          if(x===l||x===r)return j===1?'a':'0';
          if(j===0)return 'a';
          if(j===1)return ramp('bcddcb',x,l,r);
          if(j===2)return 'a';
          const band=(j-3)%4;
          if(band===3)return '0';
          if(band===0)return ramp('367765543',x,l,r);
          if(x===l+3||x===r-3)return band===1?'t':'r';
          return ramp('2345443321',x,l,r);
        });
      }
    }
  }

  function bracers(){
    const wristInk=(x,y,l,r)=>ramp(y%5===1?'34566543':y%5===0?'01111110':'124554321',x,l,r);
    if(attack){
      const elbow=[
        [[35,9,16],[42,9,17],[47,13,16]],
        [[35,14,21],[39,14,22],[46,21,24]],
        [[35,19,25],[39,21,29],[46,29,32]]
      ][phase];
      shape(arms,elbow,wristInk);
      if(!phase){
        shape(arms,[[34,15,18],[37,14,20],[43,12,19],[47,14,15]],wristInk);
        shape(arms,[[41,22,23],[47,23,27],[49,23,25]],wristInk);
      } else {
        const fore=phase===1?[[36,32,34],[39,30,35],[41,23,34],[43,21,32],[45,21,27],[46,22,24]]:
          [[40,40,42],[41,30,43],[45,29,43],[46,30,31]];
        shape(arms,fore,(x,y)=>x===(phase===1?32:41)?'c':x%4===0?'2':y%4===0?'6':'4');
      }
      for(let y=32;y<=46;y++)for(let x=0;x<w;x++){
        if(shirts[0][idx(x,y)]==='s'&&shirts[1][idx(x,y)]==='s'&&
           x>=[17,30,39][phase] && (phase!==0||y<40))body[idx(x,y)]='.';
      }
      return;
    }
    // End each gauntlet at the knuckles. The outer hand is hidden behind
    // the nearer sleeve in profile. Ignore the skin-colored shirt buckle.
    const tips=pick([[60,57],[60,60],[57,61]],[[59,57],[62,59],[61,59]],
      [[58,52],[61,52],[59,54]],[[53,58],[53,59],[55,57]],[[57,60],[60,60],[61,57]])[phase];
    // Gloves draw over the cuirass. Start below the last shoulder laces
    // so that swinging the wrist cannot erase a corner of either plate.
    for(let y=shoulderEdge+1;y<=64;y++){
      const rows=[[],[]];
      for(let x=8;x<56;x++){
        const i=idx(x,y);
        if(shirts[0][i]!=='s'&&!(y<52&&shirts[1][i]==='s'))continue;
        let side=x<mid?0:1;
        if(d===2){
          if(x<23||x>(phase===2?44:42))continue;
          if(y>=52&&x<[26,30,31][phase])continue;
          side=y<54&&x>=(phase===0?37:38)?1:0;
        } else {
          const l=pick(22,y<51?23:phase===2?29:26,0,21,22);
          if(x>l&&x<pick(42,42,0,41,42))continue;
        }
        if(shirts.every(s=>s[i]==='s')&&(d!==2||y<tips[side]||x>=(side?38:[27,33,37][phase])))body[i]='.';
        if(y<tips[side])rows[side].push(x);
      }
      rows.forEach((xs,s)=>{
        if(!xs.length)return;
        let l=xs[0],r=xs.at(-1);
        if(d===2&&s===0&&y<52)r=Math.min(r,[32,35,37][phase]);
        if(r-l>8){if(s)l=r-8;else r=l+8}
        const dy=tips[s]-y;
        if(dy>4&&r-l>=3){l--;r++}
        row(arms,y,l,r,dy<=3?'nopon':dy===4?'abcba':wristInk);
      });
    }
  }

  function lower(){
    // Separate the crossing legs by depth. The tassets overlap the top of
    // the thigh. Shin guards and soles can be equipped on their own.
    const knee=attack?[74,76]:pick([[77,75],[76,76],[73,77]],
      [[78,74],[77,75],[77,75]],[[74,77],[74,77],[75,77]],
      [[75,77],[75,77],[75,78]],[[75,77],[76,76],[73,77]])[phase];
    for(let y=55;y<H;y++){
      const split=attack?Math.round([10,13,16][phase]+Math.min(9,Math.max(0,y-62)*[.41,.34,.22][phase]))-1:
        pick(31,[33,32,31][phase],phase===2?Math.round(34-Math.min(5,Math.max(0,y-73)*.48)):27,
          [30,30,28][phase],31);
      for(let side=0;side<2;side++){
        const near=attack?side===1:d===2?side===(phase===2?0:1):side===(d===3?1:0);
        const xs=[];
        for(let x=0;x<w;x++)if(Number(x>split)===side&&legs[idx(x,y)]!=='.')xs.push(x);
        if(!xs.length)continue;
        const l=xs[0],r=xs.at(-1),dy=y-knee[side];
        for(const x of xs){
          const i=idx(x,y);
          const shoe=attack?y>=(near?92:89):/[yz]/.test(legs[i]);
          if(shoe){
            const sole=y===101||legs[i+w]==='.';
            boots[i]=sole?'k':ramp(near?'nopqppoonn':'noooonnnk',x,l,r);
          } else if(dy>=0){
            const ink=dy===0?'abbbba':dy<4?'235664321':dy===4||dy===11?'k':
              dy===5||dy===12?'rsstr':'123663321';
            boots[i]=ramp(near?ink:ink.replaceAll('6','4').replaceAll('5','3'),x,l,r);
            if(dy<3)skirt[i]='n';
          }else{
            skirt[i]=ramp(near?'nooppookk':'nnooonnk',x,l,r);
          }
        }
      }
    }
    // Lacquer skirt hangs from the belt in separate articulated panels.
    const count=d===2?2:3;
    for(let panel=0;panel<count;panel++){
      const wind=[0,-1,1][phase]*(panel===0?1:-1);
      const hem=attack?70:70+wind+(count===3&&panel===1?1:0);
      for(let y=57;y<=hem;y++){
        const j=y-57;
        const radius=half-1+Math.floor(j*.34);
        const pivot=waist+Math.round((attack?phase:0)*j*.1);
        const l=pivot-radius+Math.floor(panel*2*radius/count);
        const r=pivot-radius+Math.floor((panel+1)*2*radius/count)-1;
        row(skirt,y,l,r,(x,y,l,r)=>{
          if(x===l||x===r||y===hem)return 'k';
          if(y===hem-1)return ramp('abccba',x,l,r);
          // Compress the final plate when the hem lifts. Keep both pixels
          // of each stitch above the gold border, including its dark tip.
          if(j%4===0)return '0';
          const laceRow=j%4+(hem===69&&j>=9?1:0);
          if(laceRow>=2&&(x===l+2||x===r-2))return laceRow===2?'s':'r';
          if(j%4===1)return ramp('4566543',x,l,r);
          return ramp('2354332',x,l,r);
        });
      }
    }
  }
  helmet();cuirass();bracers();lower();
  // Cover the female shirt's higher edge without blanking the grip.
  if(attack)for(let y=23;y<=39;y++)for(let x=0;x<w;x++){
    const i=idx(x,y);
    if(body[i]==='.'&&shirts[1][i]==='s'&&shirts[0][i]!=='s')body[i]='1';
  }
  if(attack)for(let y=54;y<=60;y++)for(let x=0;x<w;x++){
    const i=idx(x,y);
    if(body[i]==='.'&&shirts.some(s=>s[i]!=='.'))body[i]='n';
  }
  if(slot===5)for(let y=57;y<=60;y++)row(body,y,21,23,'n');
  if(!attack&&d===2){
    // Sleeve crosses the lower edge of the side plate on each pass.
    for(let y=42;y<52;y++)for(let x=23;x<38;x++){
      const i=idx(x,y);
      if(shirts[0][i]==='s'&&arms[i]==='.'&&body[i]==='.')arms[i]='2';
    }
    if(!phase)for(let y=56;y<59;y++)row(body,y,35,37,y===56?'r':'n');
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
