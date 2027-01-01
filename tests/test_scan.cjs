const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const h=fs.readFileSync('app/src/main/assets/index.html','utf8');
const get=(start,end)=>h.slice(h.indexOf(start),h.indexOf(end,h.indexOf(start)));
const context=vm.createContext({Math,Number});
vm.runInContext(get('function floorPoint(', 'function goOpenings()')+get('function polygonFromAR(', "$('arScan').onclick=")+get('function validateScan(', '// END SCAN VALIDATION')+'\nfunction len(a,b){return Math.hypot(a[0]-b[0],a[1]-b[1])}',context);
const q=JSON.parse(fs.readFileSync('quest3/example_quest_scan.json','utf8'));
context.q=q;
assert.equal(vm.runInContext('validateScan(q,true)===q',context),true);
assert.equal(vm.runInContext('isSimplePolygon(polygonFromAR(q.points))',context),true);
assert.equal(vm.runInContext('JSON.stringify(polygonFromAR(q.points))',context),'[[0,0],[5,0],[5,4],[0,4]]');
const p=vm.runInContext('polygonFromAR(q.points)',context);
const area=Math.abs(p.reduce((a,b,i)=>a+b[0]*p[(i+1)%p.length][1]-p[(i+1)%p.length][0]*b[1],0))/2;
assert.equal(area,20);
for(const [field,value] of [['units','cm'],['version',2],['height',0],['points',[]],['openings',[{}]]]){
 context.bad={...q,[field]:value};assert.throws(()=>vm.runInContext('validateScan(bad,true)',context));
}
context.bad={...q,points:q.points.map((p,i)=>({...p,y:i===0?1:0}))};assert.throws(()=>vm.runInContext('validateScan(bad,true)',context));
context.bad={...q,points:[q.points[0],q.points[2],q.points[1],q.points[3]]};
assert.equal(vm.runInContext('isSimplePolygon(polygonFromAR(bad.points))',context),false);
context.door={type:'door',first:{x:1,y:0,z:0},second:{x:1.9,y:2.1,z:0}};
assert.equal(vm.runInContext('JSON.stringify(openingFromAR(q.points,polygonFromAR(q.points),0,q.height,door.first,door.second,door.type))',context),'{"type":"door","wall":0,"offset":1,"w":0.9,"h":2.1,"s":0}');
// A native opening with an explicit wall must not silently jump to a different wall.
context.explicit={...q,openings:[{...context.door,wall:0}]};
assert.equal(vm.runInContext('validateScan(explicit,true)===explicit',context),true);
assert.equal(vm.runInContext('openingFromAR(q.points,polygonFromAR(q.points),0,q.height,door.first,door.second,door.type,0).wall',context),0);
assert.throws(()=>vm.runInContext('openingFromAR(q.points,polygonFromAR(q.points),0,q.height,door.first,door.second,door.type,1)',context));
context.explicit.openings[0].wall=99;
assert.throws(()=>vm.runInContext('validateScan(explicit,true)',context));
console.log('PASS: sample Quest 20 m², polygon, units, version, bad height, points, openings, floor height, self-intersection.');
