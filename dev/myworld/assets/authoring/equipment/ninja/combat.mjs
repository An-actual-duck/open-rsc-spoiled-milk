// Combat offsets 15–17. Use the 84px Classic combat origin for every layer.
// The weapon stays entirely in slot 4. Its points cross the cuff in guard.
import {readFileSync} from 'node:fs';
import {join} from 'node:path';

const index=(x,y)=>y*84+x;
const blank=()=>Array(84*102).fill('.');
const shade=(ink,x,l,r)=>ink[Math.floor(ink.length*(x-l)/(r-l+1))];
function shape(layer,keys,ink) {
  for(let k=1;k<keys.length;k++){
    const [a,u,v]=keys[k-1], [b,w,z]=keys[k];
    for(let y=a;y<=b;y++){
      const f=(y-a)/(b-a), l=Math.round(u+(w-u)*f), r=Math.round(v+(z-v)*f);
      for(let x=l;x<=r;x++)layer[index(x,y)]=ink(x,y,l,r);
    }
  }
}
function stamp(layer,x,y,rows) {
  rows.forEach((row,j)=>[...row].forEach((c,i)=>{
    if(c!=='.')layer[index(x+i,y+j)]=c;
  }));
}
function mask(profile,phase,heads){
  const hood=blank(), dx=[-16,-11,-5][phase];
  // Register the accepted profile to the eye of each combat frame.
  for(let y=0;y<=31;y++)for(let x=19;x<42;x++){
    const c=profile[y*64+x];
    if(x<21&&y>17&&/[A-F]/.test(c))continue;
    hood[index(x+dx,y)]=c;
  }
  for(let y=9;y<=29;y++)for(let x=0;x<40;x++){
    const i=index(x,y);
    if(hood[i]==='.'&&heads.some(head=>head[i]!=='.')&&
        !(y>=16&&y<=18&&x>=31+dx))hood[i]='1';
  }
  hood[index(39+dx,18)]='1';
  // The short tie hangs in guard and trails outward with the lunge.
  if(phase===0)stamp(hood,1,15,['...BCD','..BCDC','.BCDC','.CDC','BCDC','BCBB','BB.BB','B..BA','...BB','...B']);
  if(phase===1)stamp(hood,1,15,['........BCD','.....BCDDDC','...BCDDCBCB','..CDC..BCB','.CDC..BCB','BCB..BCB','BB..BCB','...BB','...B']);
  if(phase===2)stamp(hood,2,13,['........BCCB','....BCDDDCCDCB','..BCDDCB..BCDDC','.BCB......BCDCB','BB.......BCDC','.......BCCCB','.....BCCCB','....BBBA','...BA']);
  return hood;
}
function lower(phase,base) {
  const trousers=blank(),boots=blank();
  // The toe of the leading boot stays planted at x33. The rear heel
  // rolls off the ground and comes forward under the moving hip.
  for(let y=57;y<=99;y++){
    const seam=Math.round([10,13,16][phase]+Math.min(9,Math.max(0,y-62)*[.41,.34,.22][phase]));
    for(const near of [false,true]){
      const xs=[];
      for(let x=0;x<40;x++)if((x>=seam)===near&&base[index(x,y)]!=='.')xs.push(x);
      if(!xs.length)continue;
      const l=xs[0],r=xs.at(-1),knee=near?76:74;
      for(const x of xs){
        const i=index(x,y);
        if(y>=knee-2){
          const band=(y-knee+3+Number(x>=(l+r)/2))%3;
          const wraps=near?['2334433221','2233333221','2222222111']:['122332211','122222211','111111111'];
          let c=shade(wraps[band],x,l,r);
          const ankle=near?92:89;
          if(y>=ankle-1){
            const sole=base[i+84]==='.';
            const row=near?['112222111','123332211','12333222211','1233332222211','1223322213211','1122222112211','1111111101111']:['11221111','1222211111','1222222111','1122222111','1122211111'];
            c=sole?'0':shade(row[y-ankle+1]||'1111111',x,l,r);
          }
          boots[i]=c;
          if(y>=knee){if(y<ankle)trousers[i]=c;continue;}
        }
        let c=shade(near?'ccdddccccbb':'bbccbbbaa',x,l,r);
        if(near&&y>=62&&((y-62+Math.floor(8*(x-l)/(r-l+1)))%7)<2)c='c';
        if(y===knee-1)c='b';
        trousers[i]=c;
      }
      if(near&&y>=61&&y<knee-1)trousers[index(r+1,y)]='b';
    }
  }
  return {trousers,boots};
}

function upper(phase){
  const tunic=blank(),wraps=blank();
  const torso=[
    [[23,11,18],[27,7,22],[31,6,24],[37,6,24],[46,8,22],[55,8,22],[61,8,22],[63,9,21]],
    [[23,16,23],[27,12,27],[31,10,28],[37,10,29],[46,11,26],[55,11,26],[61,11,25],[63,12,24]],
    [[23,21,29],[27,17,32],[31,15,33],[37,14,33],[46,16,31],[55,15,30],[61,15,30],[63,16,29]]
  ][phase];
  shape(tunic,torso,(x,y,l,r)=>{
    const slant=Math.floor(2*(x-l)/(r-l+1));
    if(y>=52+slant&&y<57+slant)return shade(['BCCDCCB','CDDEDCB','CCDDDCC','BCCBCCC','ABBBCBB'][y-52-slant],x,l,r);
    if(y>=60)return shade(y>=62?'bbbaaa':'bcccbba',x,l,r);
    if(y>=40&&(x-l+y+phase*2)%10<=1)return shade('bccbbbba',x,l,r);
    return shade('bccddccccbbba',x,l,r);
  });
  const sx=[6,10,14][phase];
  // Sleeve cap follows the shoulder and overlaps the upper forearm.
  shape(tunic,[[27,sx+4,sx+9],[30,sx+1,sx+10],[34,sx,sx+12],[38,sx+1,sx+11],[40,sx+4,sx+9]],
    (x,y,l,r)=>shade(y>=38?'abbbbbba':y>=36?'bbccccba':'bccdddcba',x,l,r));
  const upperArm=[
    [[35,9,15],[39,9,16],[44,10,17],[47,13,16]],
    [[35,14,21],[39,14,22],[43,18,26],[46,21,24]],
    [[35,19,25],[38,20,28],[43,25,32],[46,29,32]]
  ][phase];
  shape(wraps,upperArm,(x,y,l,r)=>shade(['233333221','223332211','222222111'][(y+Math.floor((x-l)/4))%3],x,l,r));
  if(phase===0){
    // Leave the gripping fingers open behind the shuriken in guard.
    for(let y=32;y<=38;y++)for(let x=(y===32?19:y===33?18:20);x<=(y===32?20:y===38?22:23);x++)
      tunic[index(x,y)]='.';
    shape(wraps,[[34,15,18],[37,14,21],[42,13,20],[45,13,18],[47,14,15]],
      (x,y,l,r)=>shade(['12333321','12344321','11222211'][(y+Math.floor((x-l)/4))%3],x,l,r));
    shape(wraps,[[41,22,23],[44,22,24],[47,23,27],[49,23,25]],
      (x,y,l,r)=>shade(y%3?'12221':'11111',x,l,r));
  } else {
    const forearm=phase===1?[[36,32,35],[39,30,36],[41,23,34],[43,21,32],[45,21,27],[46,22,24]]
                           :[[40,40,43],[41,30,43],[45,29,43],[46,30,31]];
    shape(wraps,forearm,(x,y,l,r)=>{
      const t=phase===1?y+Math.floor((x-23)*.46)-41:y-41;
      const band=(x+Math.floor((y-36)/3))%3;
      if(x>=(phase===1?33:40))return shade('123321',x,Math.max(l,phase===1?33:40),r);
      return ['2344321','2333321','1222221'][band][Math.max(0,Math.min(t+1,6))];
    });
  }
  return {tunic,wraps};
}
export function combat(folder,phase,profile){
  const layer=(n,b=0)=>readFileSync(join(folder,'ref','attack',phase+'-'+b+'-'+n+'.txt'),'utf8').replaceAll('\n','');
  return {hood:mask(profile.hood,phase,[layer(0),layer(0,1)]), ...upper(phase), ...lower(phase,layer(2))};
}
