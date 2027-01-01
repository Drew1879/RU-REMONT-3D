package com.ruremont.planner;

import java.util.ArrayList;
import java.util.List;

/** Homogeneous clip space: keep projected lines and polygons bounded even
 * when the user stands close to a wall or looks through the contour. */
final class ArClip {
    private static double distance(float[] p,int plane){
        switch(plane){
            case 0:return p[3]+p[0]; case 1:return p[3]-p[0];
            case 2:return p[3]+p[1]; case 3:return p[3]-p[1];
            case 4:return p[3]+p[2]; default:return p[3]-p[2];
        }
    }
    private static float[] intersect(float[] a,float[] b,double da,double db){
        double t=da/(da-db);
        float[] p=new float[4];
        for(int i=0;i<4;i++)p[i]=(float)(a[i]+t*(b[i]-a[i]));
        return p;
    }
    static boolean inside(float[] p){
        if(p==null||p.length!=4||p[3]<=0)return false;
        for(float v:p)if(!Float.isFinite(v))return false;
        for(int i=0;i<6;i++)if(distance(p,i)<-1e-5)return false;
        return true;
    }
    static float[][] segment(float[] a,float[] b){
        for(int i=0;i<6;i++){
            double da=distance(a,i),db=distance(b,i);
            if(da<0&&db<0)return null;
            if(da<0)a=intersect(a,b,da,db);
            else if(db<0)b=intersect(a,b,da,db);
        }
        return a[3]>0&&b[3]>0?new float[][]{a,b}:null;
    }
    static List<float[]> polygon(List<float[]> input){
        List<float[]> vertices=input;
        for(int i=0;i<6&&!vertices.isEmpty();i++){
            List<float[]> next=new ArrayList<>();
            float[] a=vertices.get(vertices.size()-1);
            double da=distance(a,i);
            for(float[] b:vertices){
                double db=distance(b,i);
                if((da<0)!=(db<0))next.add(intersect(a,b,da,db));
                if(db>=0)next.add(b);
                a=b;da=db;
            }
            vertices=next;
        }
        for(float[] p:vertices)if(p[3]<=0)return new ArrayList<>();
        return vertices;
    }
}
