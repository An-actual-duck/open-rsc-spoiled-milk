// Captain Katsuro's helmet. Native coordinates on the player equipment layer.
// The only inputs are coverage masks measured on the two unequipped heads.
import {readFileSync, mkdirSync} from 'node:fs';
import {join} from 'node:path';
import {spawnSync} from 'node:child_process';
import assert from 'node:assert/strict';

const root=process.argv[2], folder=join(root,'captain','kabuto');
mkdirSync(folder,{recursive:true});
const inks={
  '.':'00000000', k:'100f16', n:'201a21', m:'362831', p:'534046',
  a:'572b14', b:'a25919', c:'dc9831', d:'ffd769', e:'fff2ae',
  r:'4c1016', s:'922024', t:'cd3225', u:'f46136',
  0:'161616',1:'222222',2:'313131',3:'444444',4:'585858',5:'707070',6:'898989',7:'a4a4a4'
};
const palette=Object.fromEntries(Object.entries(inks).map(([c,hex])=>[c,Buffer.from(hex.length===6?hex+'ff':hex,'hex')]));
const ramp=(colors,t)=>colors[Math.floor(colors.length*t)];
function draw(slot) {
  const attack=slot>=15, phase=slot%3, angle=attack?2:Math.floor(slot/3);
  const pick=(...v)=>v[angle], W=attack?84:64;
  const cx=attack?[15,20,26][phase]:pick(32,30,30,30,32);
  const canvas=Array(W*102).fill('.');
  const dot=(x,y,c)=>{
    assert(Number.isInteger(x)&&x>=0&&x<W&&y>=0&&y<102&&palette[c],`frame ${slot} (${x},${y}) ${c}`);
    canvas[x+y*W]=c;
  };
  function row(y,l,r,ink){
    for(let x=l;x<=r;x++)dot(x,y,typeof ink==='string'?ramp(ink,(x-l)/(r-l+1)):ink(x,(x-l)/(r-l+1)));
  }
  function mark(x,y,lines,sign=1){
    lines.forEach((s,j)=>[...s].forEach((c,i)=>{if(c!=='.')dot(x+sign*i,y+j,c)}));
  }
  function tuft(x,y,reach,drop){
    // A tied horsehair crest sweeps down the nape. Keep its root steady as
    // the trailing point changes height, including on the short swing canvas.
    for(let j=0;j<=drop;j++){
      const t=j/drop;
      const right=x-Math.round(reach*(1-(1-t)**2.6));
      const width=Math.min(right-1,Math.round((1-t**2)*7+Math.sin(t*3.14)*2));
      row(y+j,right-width,right,t<.18?'rstuuutssr':t<.75?'rsutstssr':'rstssr');
      if(t>.48&&t<.91)row(y+j,right+2,right+Math.round(5*(1-t)+1),'rtsr');
    }
  }
  const shift=phase===0?0:phase===1?1:-1;
  if(angle===1)tuft(cx-3,4,12,14+shift);
  if(angle===2)tuft(cx-3,3,attack?[9,12,16][phase]:16,18+(attack?[0,-3,2][phase]:shift));
  function fan(pivot,left,right,reverse){
    // At rear three-quarter the upper rim crosses the crown, while the
    // visor and most of the hinge disappear behind the helmet bowl.
    const rearRim=[[-4,11],[-5,12],[-5,14],[-5,15],[-4,15],[-3,15],
      [-2,14],[-1,14],[0,13],[1,12],[2,11],[3,9],[4,7]];
    const arc=[.24,.49,.67,.80,.94,1,.94,.8,.67,.54,.42,.30,.20];
    for(let y=1;y<=arc.length;y++){
      const a=angle===3?cx+rearRim[y-1][0]:pivot-Math.round(arc[y-1]*left);
      const b=angle===3?cx+rearRim[y-1][1]:pivot+Math.round(arc[y-1]*right);
      row(y,a,b,x=>{
        const dx=(x-pivot)/(x<pivot?left:right);
        const ray=Math.atan2(dx*12,15-y)*4.6;
        const fold=Math.abs(ray-Math.round(ray));
        // Keep a shadow immediately behind the near brass finial.
        if(angle===3 && y<=4 && x>=cx-3 && x<=cx+4)return 'a';
        if(x===a||x===b||y===13)return 'a';
        if(y===1||y===2&&Math.abs(dx)>.2||y<=6&&(x-a<3||b-x<3))return reverse?'c':'e';
        if(fold<.08)return reverse?'a':'b';
        if(reverse)return fold>.32?'c':'b';
        return fold>.32?'d':'c';
      });
    }
  }
  if(angle===4)fan(cx,16,15,true);
  if(angle===3)fan(cx+5,10,10,true);
  for(let body=0;body<2;body++){
    const base=join(root,'standard','ref',attack?'attack':phase?'step'+phase:'',(attack?phase:angle)+'-'+body+'-0.txt');
    const pixels=readFileSync(base,'utf8').replaceAll('\n','');
    assert.equal(pixels.length,canvas.length);
    for(let i=0;i<pixels.length;i++)if(pixels[i]!=='.')canvas[i]='n';
  }
  // Overlapping neck plates edged in brass. Two cords pass through each.
  for(let y=13;y<=28;y++){
    const flare=Math.floor((y-13)/3);
    const l=cx-10-flare, r=cx+pick(9,8,5,8,9)+flare;
    row(y,l,r,(x,t)=>{
      if(x===l||x===r||y===28)return 'k';
      if(y===27)return ramp('abcdccba',t);
      if((y-13)%5===4)return '0';
      if((y-13)%5===0)return ramp('2356654432',t);
      if(x===l+3||x===r-3||angle>=3&&(x-cx)%7===0)return y%5===4?'u':'s';
      return ramp('12343321',t);
    });
  }
  const radii=[4,7,8,9,10,10,11,11,11,11,11];
  radii.forEach((r,j)=>{
    row(4+j,cx-r,cx+r-1,(x,t)=>{
      if(x===cx-r||x===cx+r-1)return '0';
      if(j===9)return ramp('abcddccba',t);
      if(j===10)return 'k';
      return ramp('12345765343211',t);
    });
  });
  mark(cx-4,2,['..abccba','..bcddcb','..aabbba']);
  if(angle>=3){
    // Rear knot and trailing ends are fastened on the center line.
    const back=cx+pick(0,0,0,-6,-1);
    mark(back-3,13,['..abca.', '.acddba','..bccb.','..assa.','.sutst.','.strss.','str.rs.','tr..rs.','sr...st','r.....s']);
    if(angle===3)tuft(cx-2,4,13,17+shift);
    if(angle===4){
      for(let y=4;y<=21;y++) {
        const t=(y-4)/17, mid=cx-1+Math.round(shift*t*t);
        const radius=Math.round(1+4*Math.sin((.1+.9*t)*Math.PI));
        row(y,mid-radius,mid+radius,t<.2?'rstuuttsr':t<.7?'rstutstssr':'rststsr');
      }
      mark(cx-1+shift,21,['.s.','r..']);
    }
  }else{
    const l=attack?cx:pick(26,29,31), r=attack?cx+5:pick(37,37,36);
    for(let y=16;y<=18;y++){
      row(y,l-1,r+1,'k');row(y,l,r,'.');
    }
    // Lacquered face plate below the original eyes.
    for(let y=19;y<=27;y++){
      const taper=y<24?-1:y-24;
      row(y,l+taper,r-Math.max(-1,taper-1),['rssuttssr','rsstsssr','rsstssr','rssrssr','rkkkkr','rsttsr','rstssr','rsstr','rr'][y-19]);
    }
    const nose=cx+pick(-1,5,8);
    if(angle===2){
      mark(nose-2,19,['tur','tsur','sssr','srr','kk','sr']);
      for(let y=22;y<=28;y++)row(y,cx+10,cx+13,'.');
    }else mark(nose-1,19,['.ur','stu','rss','.r.']);
    const ear=l-6;
    mark(ear,13,['a1221k','b7663n','cddcbn','bcsabn','abcb1k','.a31kn','..21k.']);
    if(angle===0)mark(r+6,13,['a1221k','b7663n','cddcbn','bcsabn','abcb1k','.a31kn','..21k.'],-1);
    row(14,l-2,cx+pick(12,13,14),'1234666543221');
    row(15,l-2,cx+pick(12,13,14),'k');
    if(angle===2){
      mark(cx+10,1,['.....ab','....bda','....dca','...bdca','...dcba','..bdda','..dtca','.bdtba','.dcba','.cca','bcb','cba','ba']);
      mark(cx+8,10,['..bcba','.bctca','actuca','.bcca','..aa']);
    }else{
      // A folding sun fan. Each ray tapers to the socket above the visor.
      const pivot=cx+(angle===1?7:0);
      fan(pivot,angle===1?14:16,angle===1?9:15,false);
      mark(pivot-3,5,['..bbb..','.bsstb.','bstttsb','bstttsb','bsstssb','.bsssb.','..bbb..']);
      mark(pivot-2,11,['.aba.','bcdda','abcca','.aba.']);
    }
  }
  return Buffer.concat(canvas.map(c=>palette[c]));
}
for(const [start,end,width] of [[0,15,64],[15,18,84]]){
  const raw=Buffer.concat(Array.from({length:end-start},(_,n)=>draw(n+start)));
  const run=spawnSync('ffmpeg',['-v','error','-f','rawvideo','-pix_fmt','rgba','-s',width+'x102','-i','-',
      '-start_number',String(start),'-threads','1','-y',join(folder,'%02d.png')],{input:raw});
  if(run.status!==0)throw Error(run.stderr.toString());
}
