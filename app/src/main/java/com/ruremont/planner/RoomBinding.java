package com.ruremont.planner;

/** One rigid local transform for an entire room; only explicit, checked
 * physical re-registration changes it. Replacing the physical root invalidates
 * the transform until a new control pair has been accepted. */
final class RoomBinding {
    private CornerFit.Result transform;
    RoomBinding(){reset();}
    void reset(){transform=new CornerFit.Result(0,0,0,0,0);}
    void invalidate(){transform=null;}
    CornerFit.Result get(){return transform;}
    boolean bind(double[][] model,double[][] observed){
        if(model.length!=2||observed.length!=2||Math.hypot(model[0][0]-model[1][0],model[0][2]-model[1][2])<.20)return false;
        CornerFit.Result fit=CornerFit.fit(model,observed,transform==null?0:transform.angle);
        if(!CornerFit.validBaseline(model,observed,fit))return false;
        if(!Double.isFinite(fit.angle)||!Double.isFinite(fit.x)||!Double.isFinite(fit.z)||!Double.isFinite(fit.y))return false;
        transform=fit;return true;
    }
}
