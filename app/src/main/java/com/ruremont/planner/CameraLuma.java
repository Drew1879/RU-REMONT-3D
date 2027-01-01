package com.ruremont.planner;
import android.media.Image;
import com.google.ar.core.*;
import java.nio.ByteBuffer;

/** A single frame's luminance and physical camera calibration. */
final class CameraLuma {
    final byte[] data; final int w,h; final float fx,fy,cx,cy; final Pose camera;
    private CameraLuma(Image im,Camera c){
        w=im.getWidth();h=im.getHeight();if(w<=0||h<=0||w>8192||h>8192)throw new IllegalArgumentException("image_dimensions");
        data=new byte[w*h];Image.Plane p=im.getPlanes()[0];ByteBuffer b=p.getBuffer();int offset=b.position();
        int rs=p.getRowStride(),ps=p.getPixelStride();
        if(rs<=0||ps<=0||(long)offset+(long)(h-1)*rs+(long)(w-1)*ps>=b.limit())throw new IllegalArgumentException("luma_stride");
        for(int y=0;y<h;y++){
            if(ps==1){b.position(offset+y*rs);b.get(data,y*w,w);}
            else for(int x=0;x<w;x++)data[y*w+x]=b.get(offset+y*rs+x*ps);
        }
        CameraIntrinsics in=c.getImageIntrinsics();int[] d=in.getImageDimensions();float[] f=in.getFocalLength(),a=in.getPrincipalPoint();
        if(d[0]<=0||d[1]<=0||f[0]<=0||f[1]<=0)throw new IllegalArgumentException("image_intrinsics");
        fx=f[0]*w/d[0];fy=f[1]*h/d[1];cx=a[0]*w/d[0];cy=a[1]*h/d[1];camera=c.getPose();
    }
    static CameraLuma read(Frame f,ArDiagnostics log,long now){
        // acquireCameraImage returns the image corresponding to THIS frame.
        // Android sensor timestamps and ARCore frame timestamp need not share a timebase.
        try(Image im=f.acquireCameraImage()){
            long ts=im.getTimestamp();
            long androidTimestamp=0;try{androidTimestamp=f.getAndroidCameraTimestamp();}catch(Exception ignored){}
            String match=ts==androidTimestamp?"android":ts==f.getTimestamp()?"ar":"different_timebase";
            CameraLuma result=new CameraLuma(im,f.getCamera());
            log.event(now,"photo_frame_ok_"+match+"_"+result.w+"x"+result.h);
            return result;
        }catch(Exception e){log.event(now,"photo_frame_error_"+e.getClass().getSimpleName());return null;}
    }
    float[] project(float[] world){
        float[] p=camera.inverse().transformPoint(world);float z=-p[2];if(z<.2f||z>8)return null;
        return new float[]{fx*p[0]/z+cx,cy-fy*p[1]/z,z};
    }
    float[] floor(int x,int y,Pose base){
        Pose p=base.inverse().compose(camera);
        float[] d=p.rotateVector(new float[]{(x-cx)/fx,(cy-y)/fy,-1});
        if(d[1]>=-.08f)return null;float t=-p.ty()/d[1];
        if(t<.12||t>8)return null;
        return new float[]{p.tx()+t*d[0],0,p.tz()+t*d[2]};
    }
}
