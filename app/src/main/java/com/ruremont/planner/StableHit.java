package com.ruremont.planner;

/** Requires an uninterrupted, nearly stationary target before permitting capture. */
final class StableHit {
    private static final float LIMIT = .055f;
    private static final long HOLD_MS = 300;
    private float x,y,z;
    private long since=-1;
    private int stage=-1;
    boolean update(int step,float px,float py,float pz,long now){
        if(!Float.isFinite(px)||!Float.isFinite(py)||!Float.isFinite(pz)){reset();return false;}
        if(since<0||stage!=step||now<since||Math.sqrt((px-x)*(px-x)+(py-y)*(py-y)+(pz-z)*(pz-z))>LIMIT){
            stage=step;x=px;y=py;z=pz;since=now;return false;
        }
        return now-since>=HOLD_MS;
    }
    void reset(){stage=-1;since=-1;}
}
