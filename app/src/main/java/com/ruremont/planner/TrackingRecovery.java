package com.ruremont.planner;

/** Reject inconsistent independently tracked corners; require consecutive consistent fits after loss. */
final class TrackingRecovery {
    private CornerFit.Result last, candidate;
    private int count;
    private boolean recovering=true;
    void reset(){last=null;lost();}
    void lost(){candidate=null;count=0;recovering=true;}
    boolean accept(CornerFit.Result fit){
        if(!fit.accepted()){lost();return false;}
        if(last!=null&&!near(last,fit,.15,.12)){lost();return false;}
        if(!recovering){last=fit;return true;}
        if(candidate==null||!near(candidate,fit,.04,.035)){candidate=fit;count=1;return false;}
        if(++count<3)return false;
        last=fit;candidate=null;recovering=false;return true;
    }
    private static boolean near(CornerFit.Result a,CornerFit.Result b,double shift,double angle){
        return Math.hypot(Math.hypot(a.x-b.x,a.z-b.z),a.y-b.y)<=shift&&
               Math.abs(Math.atan2(Math.sin(a.angle-b.angle),Math.cos(a.angle-b.angle)))<=angle;
    }
}
