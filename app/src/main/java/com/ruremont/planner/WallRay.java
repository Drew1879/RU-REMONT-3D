package com.ruremont.planner;

/** Ray intersection with the measured wall, including the empty doorway. */
final class WallRay {
    static final class Hit {
        final int wall; final double x,y,z,t;
        Hit(int wall,double x,double y,double z,double t){this.wall=wall;this.x=x;this.y=y;this.z=z;this.t=t;}
    }
    static Hit hit(double[][] poly,double[] o,double[] d,double height,int fixedWall){
        Hit best=null;
        for(int i=0;i<poly.length;i++){
            if(fixedWall>=0&&i!=fixedWall)continue;
            double[] a=poly[i],b=poly[(i+1)%poly.length];
            double ux=b[0]-a[0],uz=b[1]-a[1],l=Math.hypot(ux,uz);if(l<.1)continue;
            ux/=l;uz/=l;
            double denominator=d[0]*uz-d[2]*ux;if(Math.abs(denominator)<.05)continue;
            double t=((a[0]-o[0])*uz-(a[1]-o[2])*ux)/denominator;
            if(t<.12||t>12)continue;
            double x=o[0]+t*d[0],y=o[1]+t*d[1],z=o[2]+t*d[2],along=(x-a[0])*ux+(z-a[1])*uz;
            if(along<-.05||along>l+.05||y<-.08||y>height+.08)continue;
            along=Math.max(0,Math.min(l,along));y=Math.max(0,Math.min(height,y));
            if(best==null||t<best.t)best=new Hit(i,a[0]+along*ux,y,a[1]+along*uz,t);
        }
        return best;
    }
}
