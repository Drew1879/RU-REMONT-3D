package com.ruremont.planner;
import android.media.Image;
import com.google.ar.core.*;
import java.nio.*;

/** Use same-frame observations, anchored locally. No image content is saved. */
final class PreScanCollector {
    final PreScanMap map=new PreScanMap();
    private long depthTimestamp=-1,cloudTimestamp=-1;
    PreScanMap.Snapshot collect(Session session,Frame frame,Pose anchor,boolean depthSupported,ArDiagnostics log,long now){
        Pose inverse=anchor.inverse(), camera=inverse.compose(frame.getCamera().getPose());
        int valid=0,depthCount=0;
        try(PointCloud cloud=frame.acquirePointCloud()){
            long stamp=cloud.getTimestamp();
            FloatBuffer p=cloud.getPoints();
            Pose cameraInverse=camera.inverse();
            boolean fresh=stamp>0&&stamp!=cloudTimestamp;cloudTimestamp=stamp;
            while(p.remaining()>=4){
                float x=p.get(),y=p.get(),z=p.get(),c=p.get();
                if(c>=.55f){float[] q=inverse.transformPoint(new float[]{x,y,z});if(map.add(q[0],q[1],q[2],c)&&fresh){float[] eye=cameraInverse.transformPoint(q);if(eye[2]<-.15f&&Math.abs(eye[0])<-eye[2]&&Math.abs(eye[1])<-eye[2])valid++;}}
            }
        }catch(Exception ignored){}
        if(depthSupported)depthCount=collectDepth(frame,camera,log,now);
        map.observe(camera.rotateVector(new float[]{0,0,-1}),valid+depthCount,depthCount>=8);
        int walls=0;boolean lower=false,upper=false;
        for(Plane p:session.getAllTrackables(Plane.class)){
            if(p.getTrackingState()!=TrackingState.TRACKING||p.getSubsumedBy()!=null||p.getExtentX()*p.getExtentZ()<.20f)continue;
            float y=inverse.transformPoint(p.getCenterPose().getTranslation())[1];
            if(p.getType()==Plane.Type.VERTICAL)walls++;
            if(p.getType()==Plane.Type.HORIZONTAL_UPWARD_FACING&&y<camera.ty()-.30f)lower=true;
            if(p.getType()==Plane.Type.HORIZONTAL_DOWNWARD_FACING&&y>camera.ty()+.25f)upper=true;
        }
        return map.snapshot(walls,lower,upper);
    }
    private long depthLog=-1;
    private void depthEvent(ArDiagnostics log,long now,String status){if(depthLog<0||now-depthLog>=1500){depthLog=now;log.event(now,"prescan_depth_"+status);}}
    private int collectDepth(Frame frame,Pose pose,ArDiagnostics log,long now){
        try(Image d=frame.acquireRawDepthImage16Bits();Image c=frame.acquireRawDepthConfidenceImage()){
            if(d.getTimestamp()==depthTimestamp){depthEvent(log,now,"duplicate");return 0;}
            if(d.getTimestamp()<=0||d.getTimestamp()!=c.getTimestamp()){depthEvent(log,now,"pair_timestamp_mismatch");return 0;}
            if(d.getWidth()!=c.getWidth()||d.getHeight()!=c.getHeight()){depthEvent(log,now,"pair_size_mismatch");return 0;}
            depthTimestamp=d.getTimestamp();
            CameraIntrinsics in=frame.getCamera().getTextureIntrinsics();
            int w=d.getWidth(),h=d.getHeight();int[] dim=in.getImageDimensions();
            if(dim[0]<=0||dim[1]<=0){depthEvent(log,now,"intrinsics_dimensions");return 0;}
            float[] f=in.getFocalLength(),a=in.getPrincipalPoint();
            float fx=f[0]*w/dim[0],fy=f[1]*h/dim[1],cx=a[0]*w/dim[0],cy=a[1]*h/dim[1];
            if(fx<=0||fy<=0){depthEvent(log,now,"intrinsics_focal");return 0;}
            Image.Plane dp=d.getPlanes()[0],cp=c.getPlanes()[0];
            ByteBuffer db=dp.getBuffer().order(ByteOrder.LITTLE_ENDIAN),cb=cp.getBuffer();
            int doff=db.position(),coff=cb.position(),valid=0;
            int stride=Math.max(2,(int)Math.ceil(Math.sqrt((double)w*h/1000)));
            for(int y=0;y<h;y+=stride)for(int x=0;x<w;x+=stride){
                int di=doff+y*dp.getRowStride()+x*dp.getPixelStride(),ci=coff+y*cp.getRowStride()+x*cp.getPixelStride();
                if(di+1>=db.limit()||ci>=cb.limit())continue;
                int conf=cb.get(ci)&255,mm=db.getShort(di)&65535;
                if(conf<180||mm<300||mm>5000)continue;
                float[] q=pose.transformPoint(FloorDepthGrid.unproject(x,y,mm,fx,fy,cx,cy));
                if(map.add(q[0],q[1],q[2],conf/255f))valid++;
            }
            depthEvent(log,now,valid==0?"no_confident_samples":"accepted_"+valid);return valid;
        }catch(Exception e){depthEvent(log,now,"error_"+e.getClass().getSimpleName());return 0;}
    }
}
