package com.ruremont.planner;

/** Local, conservative texture matching. No photos leave the device. */
final class VisualPatch {
    private static final int R=5,N=(2*R+1)*(2*R+1);
    private final double[] ref;
    final float depth;
    private VisualPatch(double[] ref,float depth){this.ref=ref;this.depth=depth;}
    static final class Match {
        final int x,y; final double score;
        Match(int x,int y,double score){this.x=x;this.y=y;this.score=score;}
    }
    private static boolean fits(int w,int h,int x,int y,double step){
        int r=(int)Math.ceil(R*step);return x-r>=0&&y-r>=0&&x+r<w&&y+r<h;
    }
    static VisualPatch capture(byte[] luma,int w,int h,int x,int y,float depth){
        if(!fits(w,h,x,y,3)||depth<=0)return null;
        double[] a=new double[N];double mean=0;int k=0;
        for(int j=-R;j<=R;j++)for(int i=-R;i<=R;i++){double v=luma[(y+j*3)*w+x+i*3]&255;a[k++]=v;mean+=v/N;}
        double norm=0;for(int i=0;i<N;i++){a[i]-=mean;norm+=a[i]*a[i];}
        if(norm/N<100)return null;norm=Math.sqrt(norm);for(int i=0;i<N;i++)a[i]/=norm;
        return new VisualPatch(a,depth);
    }
    private double score(byte[] l,int w,int h,int x,int y,double step){
        if(!fits(w,h,x,y,step))return -1;
        double sum=0,sq=0,dot=0;int k=0;
        for(int j=-R;j<=R;j++)for(int i=-R;i<=R;i++){double v=l[(y+(int)Math.round(j*step))*w+x+(int)Math.round(i*step)]&255;sum+=v;sq+=v*v;dot+=v*ref[k++];}
        double var=sq-sum*sum/N;return var/N<100?-1:dot/Math.sqrt(var);
    }
    Match find(byte[] l,int w,int h,int x,int y,float expectedDepth,int radius){
        double ratio=depth/expectedDepth;if(!Double.isFinite(ratio)||ratio<.65||ratio>1.55)return null;
        double step=3*ratio,best=-1;int bx=x,by=y;
        for(int yy=y-radius;yy<=y+radius;yy+=3)for(int xx=x-radius;xx<=x+radius;xx+=3){
            double s=score(l,w,h,xx,yy,step);if(s>best){best=s;bx=xx;by=yy;}}
        int cx=bx,cy=by;
        for(int yy=cy-3;yy<=cy+3;yy++)for(int xx=cx-3;xx<=cx+3;xx++){
            double s=score(l,w,h,xx,yy,step);if(s>best){best=s;bx=xx;by=yy;}}
        if(best<.88)return null;
        double second=-1;
        for(int yy=y-radius;yy<=y+radius;yy+=3)for(int xx=x-radius;xx<=x+radius;xx+=3){
            if(Math.hypot(xx-bx,yy-by)<9)continue;
            second=Math.max(second,score(l,w,h,xx,yy,step));}
        return best-second>=.07?new Match(bx,by,best):null;
    }
}
