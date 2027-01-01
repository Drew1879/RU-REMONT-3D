/* Metric PLY point clouds. No network or third-party engine. */
(function(root,factory){if(typeof module==='object')module.exports=factory();else root.RoomCloud=factory()})(this,function(){
'use strict';
const types={char:['getInt8',1],int8:['getInt8',1],uchar:['getUint8',1],uint8:['getUint8',1],short:['getInt16',2],int16:['getInt16',2],ushort:['getUint16',2],uint16:['getUint16',2],int:['getInt32',4],int32:['getInt32',4],uint:['getUint32',4],uint32:['getUint32',4],float:['getFloat32',4],float32:['getFloat32',4],double:['getFloat64',8],float64:['getFloat64',8]};
function parse(buffer,maxPoints=100000){
 if(!(buffer instanceof ArrayBuffer)||buffer.byteLength>80*1024*1024)throw Error('Максимальный размер PLY — 80 МБ.');
 const bytes=new Uint8Array(buffer),decoder=new TextDecoder(),limit=Math.min(bytes.length,65536);
 let end=0,lines=[],start=0;
 for(let i=0;i<limit;i++)if(bytes[i]===10){let line=decoder.decode(bytes.subarray(start,i)).trim();lines.push(line);start=i+1;if(line==='end_header'){end=start;break}}
 if(!end||lines[0]!=='ply')throw Error('Не найден заголовок PLY.');
 let format='',n=-1,props=[],element='',prior=false;
 for(const line of lines.slice(1)){const t=line.split(/\s+/);if(t[0]==='format'){if(t[2]!=='1.0')throw Error('Поддерживается PLY 1.0.');format=t[1]}
 if(t[0]==='element'){element=t[1];if(element==='vertex'){if(prior||n!==-1)throw Error('Вершины должны быть первым элементом PLY.');n=Number(t[2])}else if(n===-1&&Number(t[2])>0)prior=true}
 if(t[0]==='property'&&element==='vertex'){if(!types[t[1]])throw Error('Неподдерживаемое свойство вершины.');props.push({type:t[1],name:t[2]})}}
 if(!['ascii','binary_little_endian','binary_big_endian'].includes(format)||!Number.isSafeInteger(n)||n<3||n>10000000||props.length>64)throw Error('Неподдерживаемый формат или число вершин.');
 const idx=['x','y','z'].map(k=>props.findIndex(p=>p.name===k));if(idx.some(i=>i<0))throw Error('В PLY нет координат x, y, z.');
 let stride=Math.max(1,Math.ceil(n/maxPoints)),points=[],valid=0;
 const add=(a,b,c,i)=>{if(![a,b,c].every(x=>Number.isFinite(x)&&Math.abs(x)<=10000))return;valid++;if(i%stride===0)points.push([a,b,c])};
 if(format==='ascii'){
  let offset=end;
  for(let i=0;i<n;i++){let e=bytes.indexOf(10,offset);if(e<0)e=bytes.length;if(offset>=bytes.length)throw Error('Файл PLY обрезан.');const line=decoder.decode(bytes.subarray(offset,e)).trim().split(/\s+/);if(line.length!==props.length)throw Error('Некорректная вершина PLY.');add(...idx.map(j=>Number(line[j])),i);offset=e+1;}
 }else{
  let row=0;const offsets=props.map(p=>{let o=row;row+=types[p.type][1];return o});if(end+n*row>bytes.length)throw Error('Файл PLY обрезан.');
  const d=new DataView(buffer),little=format==='binary_little_endian';
  for(let i=0;i<n;i++){let o=end+i*row;add(...idx.map(j=>d[types[props[j].type][0]](o+offsets[j],little)),i)}
 }
 if(points.length<3)throw Error('Недостаточно корректных точек.');return {points,total:n,valid};
}
function project(points,axis){const a=axis==='y'?1:axis==='x'?0:2,other=[0,1,2].filter(i=>i!==a);return points.map(p=>[p[other[0]],p[other[1]],p[a]])}
function quantile(a,p){a.sort((x,y)=>x-y);return a[Math.floor((a.length-1)*p)]}
function range(points){if(!points.length)throw Error('Нет точек.');return [0,1,2].map(i=>{let a=points.map(p=>p[i]);return [quantile(a.slice(),.01),quantile(a,.99)]})}
function slice(points,h,half){return points.filter(p=>Math.abs(p[2]-h)<=half)}
function packet(corners,height,name){
 if(!Number.isFinite(height)||height<1||height>12||corners.length<3||corners.length>200||corners.some(p=>p.length!==2||!p.every(Number.isFinite)))throw Error('Проверь контур и высоту.');
 let area=0;const cross=(a,b,c)=>(b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0]),within=(a,b,p)=>Math.abs(cross(a,b,p))<1e-8&&p.every((v,i)=>v>=Math.min(a[i],b[i])-1e-8&&v<=Math.max(a[i],b[i])+1e-8),intersects=(a,b,c,d)=>(cross(a,b,c)*cross(a,b,d)<0&&cross(c,d,a)*cross(c,d,b)<0)||within(a,b,c)||within(a,b,d)||within(c,d,a)||within(c,d,b);
 for(let i=0;i<corners.length;i++){const a=corners[i],b=corners[(i+1)%corners.length];if(Math.hypot(a[0]-b[0],a[1]-b[1])<.05)throw Error('Два угла слишком близко.');area+=a[0]*b[1]-a[1]*b[0];for(let j=i+2;j<corners.length;j++){if(i===0&&j===corners.length-1)continue;if(intersects(a,b,corners[j],corners[(j+1)%corners.length]))throw Error('Контур пересекается.');}}
 if(Math.abs(area)<.1)throw Error('Слишком малая площадь.');
 let origin=corners[0];return {format:'ru-remont-scan',version:1,units:'m',source:'rtabmap-ply-manual',name:String(name||'Комната').slice(0,120),height,points:corners.map(p=>({x:Math.round((p[0]-origin[0])*1000)/1000,y:0,z:Math.round((p[1]-origin[1])*1000)/1000})),openings:[]}
}
return {parse,project,range,slice,packet}
});
