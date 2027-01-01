/* Camera height map is intentionally separate from laser readings and mixture estimates. */
(function(root){
 'use strict';
 const STEP=.5;
 function validate(cells,p){
  if(!Array.isArray(cells)||!cells.length||cells.length>4096)throw Error('Нет пригодных ячеек сканирования.');
  const seen=new Set(),minX=Math.min(...p.map(a=>a[0])),maxX=Math.max(...p.map(a=>a[0])),minZ=Math.min(...p.map(a=>a[1])),maxZ=Math.max(...p.map(a=>a[1]));
  const safe=cells.map(c=>{
   if(!c||!Number.isInteger(c.i)||!Number.isInteger(c.j)||!Number.isInteger(c.mm)||Math.abs(c.mm)>200||c.mm%10!==0||!Number.isInteger(c.frames)||c.frames<3||c.frames>9||Math.abs(c.i)>64||Math.abs(c.j)>64||
     (c.i+1)*STEP<=minX||c.i*STEP>=maxX||(c.j+1)*STEP<=minZ||c.j*STEP>=maxZ)throw Error('Некорректная ячейка AR.');
   const k=c.i+':'+c.j;if(seen.has(k))throw Error('Повтор ячейки AR.');seen.add(k);
   return {i:c.i,j:c.j,mm:c.mm,frames:c.frames};
  });
  return {version:1,polygon:JSON.stringify(p),step:STEP,cells:safe};
 }
 function stats(cells){let min=Math.min(...cells.map(c=>c.mm)),max=Math.max(...cells.map(c=>c.mm));return {min,max,spread:max-min};}
 const api={validate,stats};
 if(typeof module!=='undefined'&&module.exports){module.exports=api;return;}
 root.FloorDepth=api;
 const $=id=>document.getElementById(id);
 function current(){
  const m=state.floorDepth;
  if(!m||m.version!==1||m.invalid||m.polygon!==JSON.stringify(state.p))return null;
  try{return validate(m.cells,state.p)}catch(e){return null;}
 }
 function render(){
  if($('floorMain').hidden)return;
  const m=current(),cv=$('depthMap');
  $('depthPanel').hidden=!m;$('depthOld').hidden=!(state.floorDepth&&!m);
  if(!m)return;
  const r=stats(m.cells);
  $('depthSummary').textContent=m.cells.length+' ячеек с данными · '+r.min+'…'+r.max+' мм · перепад по ним ≈ '+r.spread+' мм';
  const bb=cv.getBoundingClientRect();if(bb.width<40||bb.height<40)return;
  const d=devicePixelRatio||1,W=bb.width,H=bb.height;cv.width=W*d;cv.height=H*d;
  const ctx=cv.getContext('2d');ctx.setTransform(d,0,0,d,0,0);
  const x0=Math.min(...state.p.map(q=>q[0])),x1=Math.max(...state.p.map(q=>q[0])),z0=Math.min(...state.p.map(q=>q[1])),z1=Math.max(...state.p.map(q=>q[1]));
  const k=Math.min((W-32)/(x1-x0),(H-32)/(z1-z0)),ox=(W-(x1-x0)*k)/2,oz=(H-(z1-z0)*k)/2;
  const xy=(x,z)=>[ox+(x-x0)*k,oz+(z-z0)*k];
  ctx.beginPath();state.p.forEach((q,i)=>i?ctx.lineTo(...xy(...q)):ctx.moveTo(...xy(...q)));ctx.closePath();
  ctx.fillStyle='#d8d8d4';ctx.fill();ctx.save();ctx.clip();
  for(const c of m.cells){
   const t=r.spread?(c.mm-r.min)/r.spread:.5,[x,z]=xy(c.i*STEP,c.j*STEP),w=k*STEP;
   ctx.fillStyle='hsl('+(220-205*t)+',62%,64%)';ctx.fillRect(x,z,w,w);
   ctx.strokeStyle='#fff';ctx.lineWidth=1;ctx.strokeRect(x,z,w,w);
   if(w>=29){ctx.font='10px sans-serif';ctx.textAlign='center';ctx.textBaseline='middle';ctx.fillStyle='#18221b';ctx.fillText(String(c.mm),x+w/2,z+w/2);}
  }
  ctx.restore();ctx.strokeStyle='#34433a';ctx.lineWidth=2;ctx.stroke();
 }
 $('depthScan').onclick=()=>{
  if(!root.NativeRoom||typeof NativeRoom.scanFloor!=='function'){alert('Сканирование пола доступно в Android-сборке через ARCore Depth.');return;}
  if(confirm('Чтобы сохранить общую систему координат, сначала заново отметь углы пола. Новый обмер заменит контур, проёмы и мебель; прежние лазерные замеры станут неактуальны. Сохрани текущий JSON перед началом. Продолжить?'))NativeRoom.scanFloor(state.height);
 };
 $('depthCSV').onclick=()=>{
  const m=current();if(!m)return;
  const rows=[['ARCore · экспериментальные относительные оценки, не лазерные замеры'],['X начала ячейки, м','Z начала ячейки, м','Высота, мм','Кадров'],...m.cells.map(c=>[c.i*STEP,c.j*STEP,c.mm,c.frames])];
  download('RU_REMONT_floor_AR.csv','\uFEFF'+rows.map(a=>a.join(';')).join('\r\n'),'text/csv;charset=utf-8');
 };
 const previous=$('flOpen').onclick;$('flOpen').onclick=()=>{previous();render();};
 new ResizeObserver(render).observe($('depthMap'));
})(typeof window!=='undefined'?window:globalThis);
