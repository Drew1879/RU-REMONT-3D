package com.ruremont.planner;

import org.json.*;
import java.util.ArrayDeque;

/** Bounded, locally held diagnostic log. No images, location or account data. */
final class ArDiagnostics {
    private final ArrayDeque<JSONObject> log=new ArrayDeque<>();
    private long started=-1,last=-1;
    synchronized void sample(long now,long frameDeltaMs,int stage,String state,String reason,String floor,int corners,int anchors,int tracked,double fitMm,String visual,int w,int h,double renderMs){
        if(started<0)started=now;
        if(last>=0&&now-last<250)return;last=now;
        try{
            JSONObject q=new JSONObject().put("elapsed_ms",now-started).put("frame_delta_ms",frameDeltaMs).put("stage",stage)
                .put("camera",state).put("tracking_reason",reason).put("floor_anchor",floor).put("corners",corners)
                .put("anchors",anchors).put("tracked_anchors",tracked).put("fit_error_mm",Double.isFinite(fitMm)?fitMm:JSONObject.NULL)
                .put("visual",visual).put("view_width",w).put("view_height",h).put("previous_render_ms",renderMs);
            add(q);
        }catch(JSONException ignored){}
    }
    synchronized void event(long now,String name){
        if(started<0)started=now;
        try{add(new JSONObject().put("elapsed_ms",now-started).put("event",name));}catch(JSONException ignored){}
    }
    private void add(JSONObject q){if(log.size()>=2400)log.removeFirst();log.addLast(q);}
    synchronized String export(){
        try{
            JSONArray a=new JSONArray();for(JSONObject q:log)a.put(q);
            return new JSONObject().put("format","ru-remont-ar-diagnostics").put("version","0.19-alpha").put("device",android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL)
                .put("android_sdk",android.os.Build.VERSION.SDK_INT).put("samples",a).toString(2);
        }catch(JSONException e){return "{}";}
    }
}
