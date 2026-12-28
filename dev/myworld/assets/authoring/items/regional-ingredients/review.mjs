// Offline review. Use an explicit, fresh gallery path in the workspace art output.
import fs from 'node:fs';
import {fileURLToPath} from 'node:url';
import path from 'node:path';
import assert from 'node:assert/strict';
const root=fileURLToPath(new URL('.', import.meta.url));
const [dest, models] = process.argv.slice(2);
assert(dest,'Provide the review HTML output path');
const names=new Set();
function source(id) {
  const png=fs.readFileSync(path.join(root,'png',id+'.png'));
  assert.equal(png.readUInt32BE(16),48,id);
  assert.equal(png.readUInt32BE(20),32,id);
  names.add(id);
  return 'data:image/png;base64,'+png.toString('base64');
}
function art(id,cls='large') {
  return '<img alt="'+id.replaceAll('-',' ')+'" class="'+cls+'" draggable="false" src="'+source(id)+'">';
}
function title(id) {return id[0].toUpperCase()+id.slice(1).replaceAll('-',' ')}
function card(id,label=title(id)){
  return '<article><button class="sprite" data-name="'+label+'" title="Inspect '+label+'">'+art(id)+'</button><footer>'+label+art(id,'native')+'</footer></article>';
}
const woods=['base','ordinary','pine','oak','willow','palm','maple','yew','ebony','magic','blood','ice-crystal'];
const catches=['ayu','catfish','squid'].flatMap(f=>['raw','cooked','burnt'].map(state=>card(state+'-'+f)));
const plantNames={'heavenly-light':'Heavenly light mushroom','moon-shoot':'Moon bamboo shoot','sakaki':'Sakaki sprig','white-bells':'White bell flowers','horai-fruit':'Horai jewel fruit'};
const plants=['iris','camellia','white-bells','sakaki','sacred-lotus','lotus-petals','red-spider-lily','foxfire-blossom','heavenly-light','horai-fruit','moon-bamboo','moon-shoot','bamboo-stalks','bamboo-shoot'].map(id=>card(id,plantNames[id]));
const scrolls=woods.map(w=>'<article><div class="pair">'+['paper','blank-scroll'].map(id=>'<button class="sprite" data-name="'+(w==='base'?'Neutral':title(w))+' '+title(id).toLowerCase()+'">'+art(id+'-'+w)+'</button>').join('')+'</div><footer>'+(w==='base'?'Recolor master':title(w))+art('blank-scroll-'+w,'native')+'</footer></article>');
const concepts=['potion-bomb-base','potion-bomb-ember','potion-bomb-venom'].map((id,i)=>card(id,['Flask master','Ember tint','Venom tint'][i]));
const grid=(cards,cls='')=>'<div class="grid '+cls+'">'+cards.join('')+'</div>';
const food=['rice','soybeans','wasabi','persimmon'].map(id=>card(id));
const pages=[
 ['Food','Crops and catches','Four new ingredients',grid(food,'crop')+'<h2>From the water</h2>'+grid(catches,'fish')],
 ['Harvests','Flowers and cuttings','Gathered items and possible yields',grid(plants,'botany')],
 ['Scrolls','Papers and scrolls','One neutral master and eleven wood palettes',grid(scrolls,'papers')],
 ['Concepts','Ties and glass','A blessed scroll and throwable potion studies',grid([card('blank-scroll-base','Unwritten'),card('bound-scroll-base','Bound and sealed')],'crop')+'<h2>Herblaw</h2>'+grid(concepts,'fish')+'<p>Color studies only. Recipes and effects remain open.</p>'],
];
if(models) pages.push(['Models','Fields and shrine','', '<iframe title="Interactive models" sandbox="allow-scripts" srcdoc="'+fs.readFileSync(models,'utf8').replace('</style>','header>div{display:none}header{justify-content:end}body{padding:0}canvas{height:clamp(175px,30vh,365px)}</style>').replaceAll('&','&amp;').replaceAll('"','&quot;')+'"></iframe>']);
assert.deepEqual([...names].map(n=>n+'.png').sort(),fs.readdirSync(path.join(root,'png')).sort());
const html=`<!doctype html>
<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Castle town · Regional artwork</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#ede9dc;color:#273c34;font:16px/1.45 system-ui}
header,nav,footer,.bar,.controls{display:flex;align-items:center;gap:8px;flex-wrap:wrap}
header,.bar,footer{justify-content:space-between}
main,header{max-width:1470px;margin:auto;padding:0 4vw}header{padding-top:21px;padding-bottom:15px}
small{font:bold 12px monospace;letter-spacing:2px;color:#945228}
h1,h2{font:normal clamp(32px,3.4vw,47px) Georgia;margin:6px 0 0}h2{font-size:26px;margin:20px 0 12px}
button,select{padding:9px 14px;font:inherit;cursor:pointer;color:inherit;border:1px solid #b2b6a7;background:#faf7ef;border-radius:5px}
button:hover,button:focus-visible,select:hover{background:#dbe4d4}
button[aria-pressed=true]{background:#29483c;color:white;border-color:#29483c}
.bar{border-top:1px solid #c6c5b5;padding:8px 0 14px}.bar h2{margin:0}
.controls{font-size:14px}.controls select{padding:6px 8px}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,225px),1fr));gap:13px}
.crop{grid-template-columns:repeat(4,1fr)}.fish,.papers{grid-template-columns:repeat(3,1fr)}
article{overflow:hidden;border:1px solid #bcbbae;border-radius:6px;background:#faf7ef}
.pair{display:flex}.sprite{display:grid;place-items:center;width:100%;height:calc(var(--scale,3) * 32px + 10px);background:var(--surface,#565855);border:none;border-radius:0;padding:0;cursor:zoom-in;overflow:hidden}
.sprite:hover{background:var(--surface,#565855);box-shadow:inset 0 0 0 2px #d9ad61}
img{image-rendering:pixelated;display:block}.large{width:calc(var(--scale,3)*48px);max-width:100%}
footer{font:normal 19px Georgia;padding:5px 13px;gap:3px}.native{background:var(--surface,#565855);margin-left:auto}
p{color:#596a60;font-size:15px;margin:18px 0 26px}iframe{display:block;width:100%;height:calc(100vh - 152px);min-height:610px;border:0}
dialog{background:#faf7ef;color:#273c34;border-radius:8px;padding:16px;border:none;max-width:95vw}dialog::backdrop{background:#0c1417b8}dialog img{width:576px;max-width:100%;background:var(--surface,#565855)}dialog h2{margin:0}
@media(max-width:990px){.papers,.crop{grid-template-columns:repeat(2,1fr)}.botany{grid-template-columns:repeat(3,1fr)}}
@media(max-width:670px){.grid{grid-template-columns:repeat(2,1fr)}.papers{grid-template-columns:1fr}footer{font-size:16px}.sprite{height:100px}header{padding-top:12px}nav button{padding:6px}}
</style>
<header><div><small>CASTLE TOWN &nbsp; / &nbsp; ART REVIEW</small><h1></h1></div>
<nav>${pages.map(([key])=>'<button data-page="'+key+'">'+key+'</button>').join('')}</nav></header>
<main><div class="bar"><h2></h2><div class="controls"><label>Scale <select id="size"><option>1</option><option>2</option><option selected>3</option><option>4</option><option>5</option></select> ×</label>
<select id="surface" aria-label="Item background"><option value="#565855">Slate</option><option value="#929292">Inventory grey</option><option value="#435a34">Grass</option><option value="#242327">Dark</option><option value="#dfd8be">Parchment</option></select></div></div>
${pages.map(([key,label,sub,content])=>'<section hidden data-key="'+key+'" data-label="'+label+'" data-sub="'+sub+'">'+content+'</section>').join('')}
<p id="tip">The small icons show the original 48 × 32 canvas. Click a sprite for a closer look.</p></main>
<dialog><header><h2></h2><button>Close</button></header><img alt=""></dialog>
<script>
const q=s=>document.querySelector(s), all=s=>document.querySelectorAll(s);
function show(){
 const k=location.hash.slice(1);
 const page=Array.from(all('section')).find(p=>p.dataset.key===k)||q('section');
 all('section').forEach(p=>p.hidden=p!==page);
 all('nav button').forEach(b=>b.setAttribute('aria-pressed',b.dataset.page===page.dataset.key));
 q('h1').textContent=page.dataset.label;q('.bar h2').textContent=page.dataset.sub;
 q('.bar').style.display=page.dataset.sub?'flex':'none';q('#tip').hidden=!page.dataset.sub;
 document.documentElement.style.setProperty('--scale',q('#size').value);
 window.scrollTo(0,0);
}
all('nav button').forEach(b=>b.onclick=()=>location.hash=b.dataset.page);
window.onhashchange=show;show();
q('#size').onchange=e=>document.documentElement.style.setProperty('--scale',e.target.value);
q('#surface').onchange=e=>document.documentElement.style.setProperty('--surface',e.target.value);
const dlg=q('dialog');
all('.sprite').forEach(b=>b.onclick=()=>{q('dialog h2').textContent=b.dataset.name;q('dialog img').src=b.firstChild.src;dlg.showModal()});
dlg.onclick=()=>dlg.close();
</script></html>`;
fs.writeFileSync(dest,html,{flag:'wx'});
console.log(names.size+' icons in '+dest);
