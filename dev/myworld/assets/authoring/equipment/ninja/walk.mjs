// Fit two additional player poses per heading. Coordinates refer to native
// player-layer measurements, before the client flips the three reverse views.
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const at=(x,y)=>64*y+x;
const blank=()=>Array(64*102).fill('.');
const tone=(ink,t)=>ink[Math.max(0, Math.min(ink.length-1, Math.floor(t*ink.length)))];

// Screen-left and screen-right knees, plus the seam between overlapping
// legs. The two side steps have opposite depth ordering.
const strides=[
  [[76,76,31],[73,77,31]],
  [[77,75,32],[77,75,31]],
  [[74,77,27],[75,77,30]],
  [[75,77,30],[75,78,29]],
  [[76,76,31],[73,77,31]]
];
function legsFor(base,d,phase) {
  const trousers=blank(), boots=blank();
  const [kl,kr,split]=strides[d][phase-1];
  for(let y=56;y<102;y++){
    let seam=split;
    if(phase===2&&d===2) seam=Math.round(34-Math.min(5,Math.max(0,(y-73)*0.48)));
    if(phase===2&&d===3) seam=y<76?29:28;
    for(let side=0;side<2;side++){
      const knee=side?kr:kl;
      const near=d===2 ? (phase===1?side===1:side===0) : side===(d===3?1:0);
      const xs=[];
      for(let x=10;x<54;x++){
        if((x>seam)===!!side&&base[at(x,y)]!=='.')xs.push(x);
      }
      if(!xs.length)continue;
      const l=xs[0],r=xs.at(-1);
      const t=x=>(x-l)/(r-l+1);
      for(const x of xs){
        const i=at(x,y), shade=base[i];
        if(shade==='y'||shade==='z'){
          // Keep the sole on the native contact line and split the toes.
          const sole=base[i+64]==='.' || y===101;
          const toe=(d<3&&r-l>=7&&t(x)>.54&&t(x)<.69&&y>knee+17);
          if(d===0){
            const floor=phase===1?99:side?100:95;
            const arch=side?['111111111','112211211','112231221','112333211','112332211']:['111011111','221112211','232213221','223322211','223332211'];
            boots[i]=sole?'0':tone(arch[floor-y-1]||'122222211',t(x));
          } else boots[i]=sole?'0':toe?'1':shade==='y'?(near?'3':'2'):(near?'2':'1');
          continue;
        }
        if(y>=knee-2) {
          const band=(y-knee+3+Math.floor(t(x)*1.5))%3;
          const ink=(near?['244443321','233333221','222222111']:['123333221','122332211','112222111'])[band];
          let wrap=tone(ink,t(x));
          if(!near&&d===2&&phase===1)wrap=tone('1122',t(x));
          if(d===3&&phase===2&&side===0)wrap=tone('12221',t(x));
          boots[i]=wrap;
          if(y>=knee) {trousers[i]=wrap;continue;}
        }
        // Cloth folds collect above the shin. Darken the receding thigh,
        // particularly where the two legs cross in profile.
        let c=tone(near?'cddddccccbb':'abbcccdccbb',t(x));
        if(y<64) c=tone('bcccbba',t(x));
        if(d===2&&phase===2&&side===1&&y<77)c='b';
        if(d===2&&phase===1&&side===0)c='b';
        if(y>=knee-6&&(y+Math.floor(t(x)*4))%6<2)c=near?'c':'b';
        if(d===0&&side===0&&y>=62){
          // Keep the diagonal folds of the standing front thigh over the moving knee.
          const crease=(y-62+Math.floor(t(x)*9)+(phase===2?1:0))%7;
          c=t(x)>.78?'b':crease<3?'c':crease<6?'d':'c';
        }
        if(y===knee-2)c=tone('bccccbb',t(x));
        if(y===knee-1)c='b';
        trousers[i]=c;
      }
      if(y>=61&&y<knee-1)trousers[at(side?r+1:l-1,y)]=side?'b':'c';
    }
  }
  return {trousers,boots};
}

// Wrist and finger endpoints are taken separately for each arm. Side view
// crosses the chest in front. In the rear diagonal the far forearm peeks out.
const arms=[
  [[[42,60],[42,60]],[[42,57],[42,61]]],
  [[[42,62],[40,59]],[[42,61],[40,59]]],
  [[[39,61],[40,51]],[[39,59],[40,50]]],
  [[[40,53],[41,59]],[[40,55],[41,57]]],
  [[[41,60],[41,60]],[[41,61],[41,57]]]
];
function armSide(d,phase,x,y){
  if(d===2){
    if(phase===1&&x>=37&&y<52)return 1;
    if(x===23)return 0;
    if(x>=24&&x<=43) {
      if(y>=52 && x<Math.min(31,(phase===1?30:32)+(y-52)*.55))return -1;
      if(phase===1&&y<52&&x>34)return 1;
      return 0;
    }
    return -1;
  }
  if(d===1){
    if(x<=(y<51?23:phase===1?26:Math.min(y-26,29)))return 0;
    if(x>=42)return 1;
    return -1;
  }
  if(x<=(d===3?21:22))return 0;
  return x>=(d===3?41:42)?1:-1;
}
function sleeves(tunic,shirts,d,phase){
  const wraps=blank();
  const cuts=arms[d][phase-1];
  for(let y=38;y<65;y++){
    const rows=[[],[]];
    for(let x=10;x<55;x++){
      const p=at(x,y);
      const side=armSide(d,phase,x,y);
      if(side<0||y<cuts[side][0])continue;
      const [a,b]=shirts.map(layer=>layer[p]);
      // Clear the idle underlap where the swinging arm has left the torso.
      if(a==='.'&&b==='.'&&y<54&& !/[A-F]/.test(tunic[p]))tunic[p]='.';
      if(a==='s'||b==='s'){
        if(a==='s'||y<51)rows[side].push(x);
        if(a==='s'&&b==='s')tunic[p]='.';
      }else if(a!=='.'||b!=='.'){
        if(tunic[p]==='.'||tunic[p]==='1')tunic[p]=side?'b':'c';
      }
    }
    for(const side of [0,1]){
      const [top,tip]=cuts[side];
      const row=rows[side];
      if(!row.length||y>=tip)continue;
      let l=row[0], r=row.at(-1);
      // The near hand passes in front of the sash. The far hand remains
      // behind the upper arm when it swings across the player's profile.
      if(d===2&&phase===1&&y===51&&side===0)r=Math.min(r,36);
      if(y<tip-4&&r-l>2&&r-l<7){l--;r++;}
      if(r-l>8) { if(d===2||side===1)l=r-8; else r=l+8; }
      for(let x=l;x<=r;x++) {
        const t=(x-l)/(r-l+1),i=at(x,y);
        const band=(y-top+Math.floor(t*1.35))%3;
        const ink=(side===0?['24443321','23333321','22222211']:['1233321','1223321','1222221'])[band];
        wraps[i]=tone(y>=tip-5?'112332211':ink,t);
      }
    }
  }
  if(d===2) {
    // Carry the waist panel behind the swinging wrist in profile.
    for(let y=39;y<=62;y++)for(let x=23;x<=37;x++){
      const i=at(x,y);
      if(tunic[i]!=='.'||shirts.every(s=>s[i]==='.'))continue;
      if(shirts[0][i]==='s'&&shirts[1][i]==='s'&&
        (y<51||x>=(phase===1?30:32)))continue;
      tunic[i]=(y>=52&&y<=56)?'C':'c';
    }
    if(phase===2)for(let y=41;y<=42;y++)for(let x=26;x<30;x++)wraps[at(x,y)]='3';
    if(phase===1)for(let y=55;y<=58;y++)tunic[at(38,y)]='.';
  }
  if(d===3&&phase===2)wraps[at(44,50)]='1';
  return wraps;
}

function flutter(hood,d,phase,draw){
  // The knot follows the skull. Only the fabric beyond it lifts on the
  // passing pose, then trails lower on the opposite contact.
  if(d===4){
    for(let y=19;y<28;y++)for(let x=23;x<=42;x++){
      const i=at(x,y);
      if(/[A-F]/.test(hood[i]))hood[i]=(x<23||x>40)?'.':(y<25?'2':'1');
    }
    if(phase===1)draw(hood,24,19,`....BCDCBCCB
...BCDC..BCDB
..BCDC....BCDDB
.BCCB......ABBCCB
BBA...........ABB`);
    else draw(hood,25,19,`....BCDCBCCB
....CDC..BCDB
...BCDC...BCCB
...CDC.....BCCB
..BCB.......BBCB
.BCB..........BA
.BA`);
    return;
  }
  const x=[22,21,21,25][d];
  for(let yy=14;yy<26;yy++)for(let xx=x-14;xx<x-2;xx++){
    const i=at(xx,yy);
    if(/[A-F]/.test(hood[i]))hood[i]=(d===3&&xx>=21)?'2':'.';
  }
  if(phase===1)draw(hood,x-14,13,`..........CC
.......BCCDDCC
...BCCCDDBCCDCB
.BCCCBBA..BCDCB
BB.......BCDCB
........BCDCB
.......BCDCB
.....BCCDCB
....BCCBA
...BBA`);
  else draw(hood,x-14,15,`............BC
..........BCDC
......BCCDDDCB
...BCDDDDCCCB
.BCCCB...BCDC
.BB......BCDC
........BCDC
........CDC
.......BCDC
......BCCB
.....BCB
.....BA`);
}
function tails(tunic,d,phase,reverse,draw){
  // Anchor the obi at the same hip. Redraw both loose ends around the
  // forward thigh. The side facing away from the knot has no hanging ends.
  if(d===2&&!reverse)return;
  const [kx,ky,sign]=[[39,52,1], reverse?[25,53,-1]:[41,50,1],
    [35,52,1],reverse?[39,52,1]:[20,50,-1],[23,52,-1]][d];
  const [l,r]=[[21,42],[22,42],[24,37],[20,41],[21,42]][d];
  for(let y=ky+5;y<=69;y++) for(let x=kx-10;x<=kx+10;x++){
    const i=at(x,y);
    if(/[A-F]/.test(tunic[i])&&y>=57)tunic[i]=x<l||x>r||y>=63?'.':(x>33?'b':'c');
  }
  const out=(phase===2)!==reverse;
  const end=out?
    ['.ACDCCB','.ACDCBCB','.BCDC.BCB','.CDC...CCB','.CDC....BCB','BCDC.....BA','CDC','CDC','CB','B']:
    ['.ACDCCB','.ACDCBCB','.ACDC.BCB','..CDC..BCB','..CDC...BA','..CDC','..BCDC','...CDC','...BCB','....B'];
  end.forEach((row,y)=>[...row].forEach((v,x)=>{
    const i=at(kx+sign*(x-2),ky+4+y);
    if(v!=='.')tunic[i]=v;
  }));
}
export function walk(folder,d,phase,reverse,stand,draw){
  const layer=(n,b=0)=>readFileSync(join(folder,'ref','step'+phase,d+'-'+b+'-'+n+'.txt'),'utf8').replaceAll('\n','');
  const {trousers,boots}=legsFor(layer(2),d,phase);
  const tunic=stand.tunic.slice(),hood=stand.hood.slice();
  flutter(hood,d,phase,draw);
  tails(tunic,d,phase,reverse,draw);
  const wraps=sleeves(tunic,[layer(1),layer(1,1)],d,phase);
  // Clean up the slivers behind the moving hand where the sash is occluded.
  if(!d&&phase===1)tunic[at(44,59)]='.';
  if(d===1&&phase===1)tunic[at(48,58)]='.';
  if(d===3&&phase===1&&!reverse)tunic[at(21,64)]='.';
  if(d===2&&reverse&&phase===2){
    for(let y=59;y<61;y++)for(let x=41;x<=42;x++)tunic[at(x,y)]='.';
  }
  return {hood,wraps,tunic,trousers,boots};
}
