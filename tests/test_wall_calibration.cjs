const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const h=fs.readFileSync('app/src/main/assets/index.html','utf8');
const get=(start,end)=>h.slice(h.indexOf(start),h.indexOf(end,h.indexOf(start)));
const context=vm.createContext({Math,Number});
vm.runInContext(get('function calibratedWall(', '// END WALL CALIBRATION')+get('function isSimplePolygon(', "$('arScan').onclick=")+'\nfunction len(a,b){return Math.hypot(a[0]-b[0],a[1]-b[1])}',context);
assert.equal(vm.runInContext('JSON.stringify(calibratedWall([[0,0],[5,0],[5,4],[0,4]],0,4800,[]))',context),'[[0,0],[4.8,0],[5,4],[0,4]]');
assert.throws(()=>vm.runInContext('calibratedWall([[0,0],[5,0],[5,4],[0,4]],0,1000,[{wall:0,offset:2,w:1}])',context));
assert.throws(()=>vm.runInContext('calibratedWall([[0,0],[5,0],[5,4],[0,4]],0,0,[])',context));
console.log('PASS: laser length correction, opening constraint and invalid entry');
