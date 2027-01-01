package com.ruremont.planner;

/** Fit a rigid horizontal room model to independently tracked corner positions. */
final class CornerFit {
    static final double MAX_ERROR=.08; // reject conflicting anchors instead of stretching walls
    static final class Result {
        final double angle,x,y,z,error;
        Result(double angle,double x,double y,double z,double error){this.angle=angle;this.x=x;this.y=y;this.z=z;this.error=error;}
        boolean accepted(){return Double.isFinite(error)&&error<=MAX_ERROR;}
        double[] transform(double[] p){
            double c=Math.cos(angle),s=Math.sin(angle);
            return new double[]{c*p[0]-s*p[2]+x,p[1]+y,s*p[0]+c*p[2]+z};
        }
    }
    static double baselineError(double[][] m,double[][] q){
        return Math.abs(Math.hypot(m[0][0]-m[1][0],m[0][2]-m[1][2])-Math.hypot(q[0][0]-q[1][0],q[0][2]-q[1][2]));
    }
    // Two endpoints must agree in length before a rigid mapping is trusted.
    static boolean validBaseline(double[][] model,double[][] observed,Result fit){
        return baselineError(model,observed)<=.10&&fit.accepted();
    }
    static Result fit(double[][] model,double[][] observed,double priorAngle){
        if(model.length==0||model.length!=observed.length)throw new IllegalArgumentException();
        int n=model.length;double[] a=new double[3],b=new double[3];
        for(int i=0;i<n;i++)for(int j=0;j<3;j++){a[j]+=model[i][j]/n;b[j]+=observed[i][j]/n;}
        double dot=0,cross=0,spread=0;
        for(int i=0;i<n;i++){
            double x=model[i][0]-a[0],z=model[i][2]-a[2],u=observed[i][0]-b[0],v=observed[i][2]-b[2];
            dot+=x*u+z*v;cross+=x*v-z*u;spread+=x*x+z*z;
        }
        double angle=n>1&&spread>.005?Math.atan2(cross,dot):priorAngle;
        double c=Math.cos(angle),s=Math.sin(angle);
        double x=b[0]-c*a[0]+s*a[2],y=b[1]-a[1],z=b[2]-s*a[0]-c*a[2];
        Result r=new Result(angle,x,y,z,0);double max=0;
        for(int i=0;i<n;i++){double[] p=r.transform(model[i]);max=Math.max(max,Math.hypot(Math.hypot(p[0]-observed[i][0],p[2]-observed[i][2]),p[1]-observed[i][1]));}
        return new Result(angle,x,y,z,max);
    }
}
