const assert=require('node:assert/strict'),C=require('../app/src/main/assets/cloud-core.js');
const ab=b=>b.buffer.slice(b.byteOffset,b.byteOffset+b.byteLength);
const head=(format,fields,count)=>'ply\nformat '+format+' 1.0\nelement vertex '+count+'\n'+fields+'\nend_header\n';
let ascii=Buffer.from(head('ascii','property float x\nproperty float y\nproperty float z\nproperty uchar red',4)+'0 0 1 255\n4 0 1 0\n4 3 1 3\n0 3 1 0\n');
assert.deepEqual(C.parse(ab(ascii)).points,[[0,0,1],[4,0,1],[4,3,1],[0,3,1]]);
for(let le of [true,false]){
 const h=Buffer.from(head(le?'binary_little_endian':'binary_big_endian','property uchar red\nproperty float y\nproperty double z\nproperty float x',4)),b=Buffer.alloc(68);
 for(let i=0;i<4;i++){let p=[[0,0,1],[4,0,1],[4,3,1],[0,3,1]][i],o=i*17;b[o]=255;b[le?'writeFloatLE':'writeFloatBE'](p[1],o+1);b[le?'writeDoubleLE':'writeDoubleBE'](p[2],o+5);b[le?'writeFloatLE':'writeFloatBE'](p[0],o+13)}
 assert.deepEqual(C.parse(ab(Buffer.concat([h,b]))).points,[[0,0,1],[4,0,1],[4,3,1],[0,3,1]]);
 assert.throws(()=>C.parse(ab(Buffer.concat([h,b.subarray(0,40)]))),/обрезан/);
}
const pr=C.project([[1,2,3],[2,3,4]],'y');assert.deepEqual(pr,[[1,3,2],[2,4,3]]);assert.equal(C.slice(pr,2,.1).length,1);
const result=C.packet([[10,10],[14,10],[14,13],[10,13]],2.8,'Test');assert.equal(result.points[2].x,4);assert.equal(result.points[2].z,3);assert.equal(result.height,2.8);
assert.throws(()=>C.packet([[0,0],[4,3],[0,3],[4,0]],2.8),/пересекается/);assert.throws(()=>C.packet([[0,0],[0,0],[1,1]],2.8),/близко/);
assert.throws(()=>C.parse(ab(Buffer.from('not ply'))),/заголовок/);
console.log('PASS: ASCII, binary LE/BE, reordered properties, truncation, axes, slice, metric packet, invalid contours');
