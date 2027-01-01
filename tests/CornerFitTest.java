package com.ruremont.planner;
public class CornerFitTest {
 static void near(double a,double b){if(Math.abs(a-b)>1e-6)throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
  double[][] p={{0,0,0},{3,0,0},{3,0,4},{0,0,4}};
  double[][] q={{.3,.04,-.2},{.3,.04,2.8},{-3.7,.04,2.8},{-3.7,.04,-.2}};
  CornerFit.Result r=CornerFit.fit(p,q,0);
  if(!r.accepted())throw new AssertionError("rigid shift rejected");
  near(r.angle,Math.PI/2);near(r.x,.3);near(r.y,.04);near(r.z,-.2);
  for(int i=0;i<p.length;i++){double[] t=r.transform(p[i]);for(int j=0;j<3;j++)near(t[j],q[i][j]);}
  double[] a=r.transform(p[0]),b=r.transform(p[2]);near(Math.hypot(a[0]-b[0],a[2]-b[2]),5);
  q[2][0]+=.4;if(CornerFit.fit(p,q,0).accepted())throw new AssertionError("conflicting anchor accepted");
  CornerFit.Result one=CornerFit.fit(new double[][]{{3,0,0}},new double[][]{{.3,.04,2.8}},Math.PI/2);
  near(one.angle,Math.PI/2);near(one.x,.3);near(one.z,-.2);
  near(CornerFit.baselineError(new double[][]{{0,0,0},{3,0,0}},new double[][]{{1,0,1},{1,0,4}}),0);
  near(CornerFit.baselineError(new double[][]{{0,0,0},{3,0,0}},new double[][]{{1,0,1},{1,0,4.2}}),.2);
  System.out.println("PASS: rigid rotation/translation, unchanged lengths, single corner, conflicting anchor rejection.");
 }
}
