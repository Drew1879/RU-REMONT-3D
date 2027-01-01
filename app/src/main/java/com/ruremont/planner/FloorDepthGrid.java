package com.ruremont.planner;

import java.util.*;

/** Experimental relative floor heights, in the same anchor frame as the contour.
 * One robust observation per cell per new raw-depth frame; never interpolates.
 */
final class FloorDepthGrid {
    static final double STEP=.5;
    static final int CONFIDENCE=200;
    static final double MAX_Y=.20;
    private final double ox,oz,ux,uz;
    private final double[][] polygon;
    private final Map<Long,ArrayList<Double>> frame=new HashMap<>();
    private final Map<Long,ArrayDeque<Double>> history=new HashMap<>();
    FloorDepthGrid(double[][] corners) {
        ox=corners[0][0]; oz=corners[0][1];
        double dx=corners[1][0]-ox,dz=corners[1][1]-oz,l=Math.hypot(dx,dz);
        if(l<.1)throw new IllegalArgumentException("Invalid first edge");
        ux=dx/l;uz=dz/l;
        polygon=new double[corners.length][2];
        for(int i=0;i<corners.length;i++){
            double[] p=plan(corners[i][0],corners[i][1]);
            polygon[i][0]=Math.round(p[0]*1000)/1000.0;
            polygon[i][1]=Math.round(p[1]*1000)/1000.0;
        }
    }
    double[] plan(double x,double z){x-=ox;z-=oz;return new double[]{x*ux+z*uz,-x*uz+z*ux};}
    double[] anchor(double x,double z){return new double[]{ox+x*ux-z*uz,oz+x*uz+z*ux};}
    private boolean inside(double x,double z){
        boolean in=false;
        for(int i=0,j=polygon.length-1;i<polygon.length;j=i++){
            double[] a=polygon[j],b=polygon[i];
            if((a[1]>z)!=(b[1]>z)&&x<(b[0]-a[0])*(z-a[1])/(b[1]-a[1])+a[0])in=!in;
        }
        return in;
    }
    static float[] unproject(int x,int y,int depth,float fx,float fy,float cx,float cy){
        float d=depth/1000f;
        return new float[]{d*(x-cx)/fx,d*(cy-y)/fy,-d};
    }
    void beginFrame(){frame.clear();}
    void add(double ax,double y,double az,int confidence){
        if(!Double.isFinite(ax)||!Double.isFinite(y)||!Double.isFinite(az)||Math.abs(y)>MAX_Y||confidence<CONFIDENCE)return;
        double[] p=plan(ax,az);
        if(!inside(p[0],p[1]))return;
        int x=(int)Math.floor(p[0]/STEP),z=(int)Math.floor(p[1]/STEP);
        long key=((long)x<<32)|(z&0xffffffffL);
        ArrayList<Double> list=frame.computeIfAbsent(key,k->new ArrayList<>());
        if(list.size()<256)list.add(y*1000);
    }
    private static double median(List<Double> values){
        ArrayList<Double> a=new ArrayList<>(values);Collections.sort(a);
        int n=a.size();return (a.get((n-1)/2)+a.get(n/2))/2;
    }
    void finishFrame(){
        for(Map.Entry<Long,ArrayList<Double>> e:frame.entrySet()){
            ArrayList<Double> a=e.getValue();
            if(a.size()<5)continue;
            Collections.sort(a);
            if(a.get(a.size()*4/5)-a.get(a.size()/5)>80)continue;
            ArrayDeque<Double> h=history.computeIfAbsent(e.getKey(),k->new ArrayDeque<>());
            if(h.size()>=9)h.removeFirst();
            h.addLast(median(a));
        }
    }
    static final class Cell{
        final int x,z,frames,mm;
        Cell(int x,int z,int frames,int mm){this.x=x;this.z=z;this.frames=frames;this.mm=mm;}
    }
    List<Cell> cells(){
        ArrayList<Cell> out=new ArrayList<>();
        for(Map.Entry<Long,ArrayDeque<Double>> e:history.entrySet()){
            ArrayList<Double> a=new ArrayList<>(e.getValue());
            if(a.size()<3)continue;
            Collections.sort(a);
            if(a.get(a.size()-1)-a.get(0)>80)continue;
            long k=e.getKey();
            out.add(new Cell((int)(k>>32),(int)k,a.size(),(int)Math.round(median(a)/10)*10));
        }
        out.sort(Comparator.comparingInt((Cell c)->c.z).thenComparingInt(c->c.x));
        return out;
    }
}
