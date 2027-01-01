package com.ruremont.planner;

import java.util.LinkedHashMap;

/** Bounded, approximate metre-space cloud for one AR session. GL-thread writer;
 * immutable snapshots may be passed to the UI. Coverage means view directions,
 * not percentage of physical room surfaces. */
final class PreScanMap {
    static final int LIMIT=20000;
    static final double STEP=.08;
    private final LinkedHashMap<Long,float[]> points=new LinkedHashMap<>();
    private int sectors=0,frames=0,depthFrames=0;
    private boolean down=false,up=false;
    static final class Snapshot {
        final float[] xyz;
        final int sectors,frames,depthFrames;
        final boolean down,up;
        final int walls;
        final boolean lowerPlane,upperPlane;
        Snapshot(float[] p,int sectors,int frames,int depthFrames,boolean down,boolean up,int walls,boolean lower,boolean upper){
            xyz=p;this.sectors=sectors;this.frames=frames;this.depthFrames=depthFrames;this.down=down;this.up=up;this.walls=walls;lowerPlane=lower;upperPlane=upper;
        }
        int count(){return xyz.length/3;}
        int directions(){return Integer.bitCount(sectors);}
        boolean sufficient(){return frames>=24&&directions()>=5&&down&&up&&walls>=2&&lowerPlane&&count()>=200;}
        String ply(){
            StringBuilder b=new StringBuilder(160+xyz.length*12);
            b.append("ply\nformat ascii 1.0\ncomment RU REMONT approximate AR cloud; metres; Y up\nelement vertex ").append(count())
                .append("\nproperty float x\nproperty float y\nproperty float z\nend_header\n");
            for(int i=0;i<xyz.length;i+=3)b.append(xyz[i]).append(' ').append(xyz[i+1]).append(' ').append(xyz[i+2]).append('\n');
            return b.toString();
        }
    }
    boolean add(float x,float y,float z,float confidence){
        if(!Float.isFinite(x)||!Float.isFinite(y)||!Float.isFinite(z)||!Float.isFinite(confidence)||confidence<.55f||Math.abs(x)>15||Math.abs(y)>15||Math.abs(z)>15)return false;
        long i=(long)Math.floor(x/STEP)+256,j=(long)Math.floor(y/STEP)+256,k=(long)Math.floor(z/STEP)+256;
        long key=(i<<20)|(j<<10)|k;
        if(!points.containsKey(key)&&points.size()<LIMIT)points.put(key,new float[]{x,y,z});
        return true;
    }
    void observe(float[] direction,int observations,boolean depth){
        if(observations<8)return;
        frames++;if(depth)depthFrames++;
        if(direction[1]<-.35f)down=true;
        if(direction[1]>.35f)up=true;
        if(Math.abs(direction[1])<.75f){
            int bin=(int)Math.floor((Math.atan2(direction[0],-direction[2])+Math.PI+Math.PI/8)/(Math.PI/4))&7;
            sectors|=1<<bin;
        }
    }
    Snapshot snapshot(int walls,boolean lower,boolean upper){
        float[] xyz=new float[points.size()*3];int i=0;
        for(float[] p:points.values()){xyz[i++]=p[0];xyz[i++]=p[1];xyz[i++]=p[2];}
        return new Snapshot(xyz,sectors,frames,depthFrames,down,up,walls,lower,upper);
    }
}
