package com.ruremont.planner;
public class PreScanMapTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        PreScanMap m=new PreScanMap();
        check(!m.add(Float.NaN,0,0,1));check(!m.add(0,0,0,.2f));check(!m.add(30,0,0,1));
        check(m.add(0,0,0,1));check(m.add(.01f,.01f,.01f,1));check(m.snapshot(0,false,false).count()==1);
        for(int i=0;i<220;i++)m.add(i%20*.12f,(i/20)*.12f,2,1);
        check(!m.snapshot(2,true,true).sufficient());
        for(int i=0;i<32;i++){double a=i*Math.PI/4;m.observe(new float[]{(float)Math.sin(a),0,(float)-Math.cos(a)},20,i>16);}
        m.observe(new float[]{0,-1,0},20,true);m.observe(new float[]{0,1,0},20,true);
        PreScanMap.Snapshot s=m.snapshot(2,true,false);
        check(s.directions()==8&&s.sufficient()&&s.depthFrames>0);
        check(!m.snapshot(1,true,false).sufficient());check(!m.snapshot(2,false,false).sufficient());
        String ply=s.ply();check(ply.contains("element vertex "+s.count()+"\n")&&ply.contains("property float y"));
        check(ply.split("end_header\n")[1].split("\n").length==s.count());
        for(int i=0;i<30000;i++)m.add(i%300*.081f-12,(i/300)*.081f,3,1);
        check(m.snapshot(2,true,false).count()<=PreScanMap.LIMIT);
        check(s.count()==221);
        System.out.println("PASS: prescan voxels, confidence, 8 directions, readiness, bounded map, immutable snapshot and PLY");
    }
}
