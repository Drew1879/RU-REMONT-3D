package com.ruremont.planner;
public class RoomBindingTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static double distance(double[] a,double[] b){return Math.hypot(a[0]-b[0],a[2]-b[2]);}
    public static void main(String[] args){
        RoomBinding r=new RoomBinding();
        double[][] m={{0,0,0},{4,0,0}};
        check(r.get()!=null&&distance(r.get().transform(m[0]),r.get().transform(m[1]))==4);
        double[][] q={{2,0,1},{2,0,5}};
        check(r.bind(m,q));CornerFit.Result first=r.get();
        double[] a=first.transform(m[0]),b=first.transform(m[1]);
        check(distance(a,q[0])<1e-8&&distance(b,q[1])<1e-8);
        check(Math.abs(distance(a,b)-4)<1e-8);
        check(!r.bind(m,new double[][]{{2,0,1},{2,0,5.3}}));check(r.get()==first);
        r.invalidate();check(r.get()==null);
        check(!r.bind(m,new double[][]{{2,0,1},{2,0,5.3}})&&r.get()==null);
        check(r.bind(m,q)&&r.get()!=null);
        r.reset();check(r.get().angle==0&&r.get().x==0);
        System.out.println("PASS: common root, geometry invariant, bad control rejection, re-anchor requires explicit control");
    }
}
