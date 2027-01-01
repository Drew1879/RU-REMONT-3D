(function(){
const $=id=>document.getElementById(id),C=window.RoomCloud;
let cloud=null,projected=[],walls=[],corners=[],bounds=null,view=null,zoom=1,center=null;
const panel=$('cloudPanel'),canvas=$('cloudCanvas'),ctx=canvas.getContext('2d');
const status=s=>$('cloudStatus').textContent=s;
function clearCorners(){corners=[];draw()}
function setup(){
 projected=C.project(cloud.points,$('cloudAxis').value);bounds=C.range(projected);const z=bounds[2];center=bounds.slice(0,2).map(b=>(b[0]+b[1])/2);zoom=1;
 $('cloudLevel').min=z[0];$('cloudLevel').max=z[1];$('cloudLevel').value=String(z[0]+(z[1]-z[0])*.42);corners=[];updateSlice();
}
function updateSlice(){if(!cloud)return;let h=Number($('cloudLevel').value),w=Number($('cloudBand').value);walls=C.slice(projected,h,w/2);$('cloudLevelText').textContent=h.toFixed(2)+' м · '+walls.length.toLocaleString('ru-RU')+' точек';draw()}
function draw(){
 if(!cloud)return;
 const rect=canvas.getBoundingClientRect();const w=Math.max(100,Math.round(rect.width)),h=Math.max(100,Math.round(rect.height));if(canvas.width!==w||canvas.height!==h){canvas.width=w;canvas.height=h}
 ctx.fillStyle='#111b21';ctx.fillRect(0,0,w,h);
 const scale=zoom*Math.min((w-32)/Math.max(.1,bounds[0][1]-bounds[0][0]),(h-32)/Math.max(.1,bounds[1][1]-bounds[1][0]));
 view={scale,w,h};const screen=p=>[w/2+(p[0]-center[0])*scale,h/2-(p[1]-center[1])*scale];
 ctx.fillStyle='#92b8c2';for(let p of walls){const [x,y]=screen(p);if(x>=0&&x<w&&y>=0&&y<h)ctx.fillRect(x,y,1.5,1.5)}
 if(corners.length){ctx.strokeStyle='#ffbc63';ctx.lineWidth=2;ctx.beginPath();corners.forEach((p,i)=>{const a=screen(p);i?ctx.lineTo(...a):ctx.moveTo(...a)});ctx.stroke();if(corners.length>=3){ctx.setLineDash([5,4]);ctx.beginPath();ctx.moveTo(...screen(corners[corners.length-1]));ctx.lineTo(...screen(corners[0]));ctx.stroke();ctx.setLineDash([])}
 corners.forEach((p,i)=>{const [x,y]=screen(p);ctx.fillStyle='#ffbc63';ctx.beginPath();ctx.arc(x,y,5,0,Math.PI*2);ctx.fill();ctx.font='14px sans-serif';ctx.fillText(String(i+1),x+8,y-7)})}
 ctx.fillStyle='#fff';ctx.font='12px sans-serif';const meter=Math.min(scale,w-25);ctx.fillRect(12,h-20,meter,2);ctx.fillText((meter/scale).toFixed(2)+' м',12,h-27);
 $('cloudCount').textContent=corners.length+' углов';$('cloudApply').disabled=corners.length<3;
}
$('cloudOpen').onclick=()=>{panel.hidden=false;panel.scrollIntoView({block:'start'});draw()};
$('cloudClose').onclick=()=>{panel.hidden=true};
$('cloudPick').onclick=()=>$('cloudFile').click();
$('cloudFile').onchange=async()=>{
 const file=$('cloudFile').files[0];if(!file)return;try{if(file.size>80*1024*1024)throw Error('Максимум 80 МБ.');status('Читаю PLY…');await new Promise(r=>setTimeout(r,30));const candidate=C.parse(await file.arrayBuffer());cloud=candidate;setup();status('Загружено '+cloud.valid.toLocaleString('ru-RU')+' точек. Масштаб в метрах; проверь ось высоты и сечение.');}catch(e){status(e.message)}finally{$('cloudFile').value=''}
};
$('cloudAxis').onchange=()=>{if(cloud){if(corners.length&&!confirm('Сменить ось и сбросить углы?')){ $('cloudAxis').value=projectedAxis;return;}projectedAxis=$('cloudAxis').value;setup()}};let projectedAxis=$('cloudAxis').value;
$('cloudLevel').oninput=updateSlice;$('cloudBand').onchange=updateSlice;
$('cloudUndo').onclick=()=>{corners.pop();draw()};$('cloudReset').onclick=clearCorners;
$('cloudZoomIn').onclick=()=>{zoom=Math.min(8,zoom*1.35);draw()};$('cloudZoomOut').onclick=()=>{zoom=Math.max(.5,zoom/1.35);draw()};
let down=null;canvas.addEventListener('pointerdown',e=>{if(!view)return;canvas.setPointerCapture(e.pointerId);down={x:e.clientX,y:e.clientY,c:center.slice(),moved:false}});
canvas.addEventListener('pointermove',e=>{if(!down)return;let dx=e.clientX-down.x,dy=e.clientY-down.y;if(Math.hypot(dx,dy)>7||down.moved){down.moved=true;center=[down.c[0]-dx/view.scale,down.c[1]+dy/view.scale];draw()}});
canvas.addEventListener('pointerup',e=>{if(!down)return;const tap=!down.moved;down=null;if(!tap||!walls.length||corners.length>=200)return;const r=canvas.getBoundingClientRect();corners.push([center[0]+(e.clientX-r.left-view.w/2)/view.scale,center[1]-(e.clientY-r.top-view.h/2)/view.scale]);draw()});
canvas.addEventListener('pointercancel',()=>down=null);
$('cloudApply').onclick=()=>{try{const packet=C.packet(corners,Number($('cloudHeight').value),$('cloudName').value);if(!confirm('Заменить текущий план? Проёмы и мебель потребуется добавить заново.'))return;window.applyNativeScan(packet);panel.hidden=true;}catch(e){status(e.message)}};
window.addEventListener('resize',()=>{if(!panel.hidden)draw()});
})();
