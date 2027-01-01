package com.ruremont.planner;

import android.media.Image;
import com.google.ar.core.*;
import com.google.ar.core.exceptions.NotYetAvailableException;
import java.nio.*;
import java.util.*;
import org.json.*;

/** GL-thread only. UI receives immutable JSON snapshots, not live AR objects. */
final class RawFloorScan {
    final FloorDepthGrid grid;
    private long timestamp=-1,lastTime=-1,lastLog=-1;
    private void depthEvent(ArDiagnostics log,long now,String status){if(lastLog<0||now-lastLog>=1500){lastLog=now;log.event(now,"floor_depth_"+status);}}
    RawFloorScan(double[][] corners){grid=new FloorDepthGrid(corners);}
    boolean collect(Frame frame,Pose inverse,long now,ArDiagnostics log) {
        if(lastTime>=0&&now-lastTime<180)return false;
        Camera camera=frame.getCamera();
        Pose pose=inverse.compose(camera.getPose());
        if(pose.rotateVector(new float[]{0,0,-1})[1]>-.45f)return false;
        try(Image d=frame.acquireRawDepthImage16Bits();Image c=frame.acquireRawDepthConfidenceImage()){
            if(d.getTimestamp()==timestamp){depthEvent(log,now,"duplicate");return false;}
            if(d.getTimestamp()<=0||d.getTimestamp()!=c.getTimestamp()){depthEvent(log,now,"pair_timestamp_mismatch");return false;}
            if(d.getWidth()!=c.getWidth()||d.getHeight()!=c.getHeight()){depthEvent(log,now,"pair_size_mismatch");return false;}
            timestamp=d.getTimestamp();lastTime=now;
            CameraIntrinsics k=camera.getTextureIntrinsics();
            int w=d.getWidth(),h=d.getHeight();int[] dim=k.getImageDimensions();
            if(dim[0]<=0||dim[1]<=0)return false;
            float[] f=k.getFocalLength(),p=k.getPrincipalPoint();
            float fx=f[0]*w/dim[0],fy=f[1]*h/dim[1],cx=p[0]*w/dim[0],cy=p[1]*h/dim[1];
            if(fx<=0||fy<=0)return false;
            Image.Plane dp=d.getPlanes()[0],cp=c.getPlanes()[0];
            ByteBuffer db=dp.getBuffer().order(ByteOrder.LITTLE_ENDIAN),cb=cp.getBuffer();
            int doff=db.position(),coff=cb.position();
            grid.beginFrame();
            int stride=Math.max(2,(int)Math.ceil(Math.sqrt((double)w*h/6000)));
            for(int y=0;y<h;y+=stride)for(int x=0;x<w;x+=stride){
                int di=doff+y*dp.getRowStride()+x*dp.getPixelStride(),ci=coff+y*cp.getRowStride()+x*cp.getPixelStride();
                if(di+1>=db.limit()||ci>=cb.limit())continue;
                int conf=cb.get(ci)&255,mm=db.getShort(di)&65535;
                if(conf<FloorDepthGrid.CONFIDENCE||mm<300||mm>3000)continue;
                float[] q=pose.transformPoint(FloorDepthGrid.unproject(x,y,mm,fx,fy,cx,cy));
                grid.add(q[0],q[1],q[2],conf);
            }
            grid.finishFrame();depthEvent(log,now,"frame_accepted");
            return true;
        }catch(Exception e){depthEvent(log,now,"error_"+e.getClass().getSimpleName());return false;}
    }
    JSONArray json() throws JSONException{
        JSONArray a=new JSONArray();
        for(FloorDepthGrid.Cell c:grid.cells())a.put(new JSONObject().put("i",c.x).put("j",c.z).put("mm",c.mm).put("frames",c.frames));
        return a;
    }
}
