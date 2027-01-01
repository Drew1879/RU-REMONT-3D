package com.ruremont.planner;
public class LocalWallTest {
 static void near(double a,double b){if(Math.abs(a-b)>1e-6)throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
  double[][] room={{0,0,0},{5,0,0},{5,0,4},{0,0,4}};
  double[][] drifted={{.8,0,.4},{5.8,0,.4},{5.2,0,4.1},{.2,0,4.1}};
  if(CornerFit.fit(room,drifted,0).accepted())throw new AssertionError("global drift should conflict");
  double[][] model={room[0],room[1]}, observed={drifted[0],drifted[1]};
  CornerFit.Result local=CornerFit.fit(model,observed,0);
  if(!CornerFit.validBaseline(model,observed,local))throw new AssertionError("local wall must remain usable");
  double[] door=local.transform(new double[]{1.9,2.1,0});near(door[0],2.7);near(door[1],2.1);near(door[2],.4);
  near(room[2][0],5);near(room[2][2],4);
  observed=new double[][]{{.8,0,.4},{6.1,0,.4}};
  if(CornerFit.validBaseline(model,observed,CornerFit.fit(model,observed,0)))throw new AssertionError("wall length changed");
  observed=new double[][]{{.8,0,.4},{.8,0,5.4}};
  CornerFit.Result rotated=CornerFit.fit(model,observed,0);
  if(!CornerFit.validBaseline(model,observed,rotated))throw new AssertionError("rotated wall rejected");
  near(rotated.transform(new double[]{1,0,0})[2],1.4);
  System.out.println("PASS: local wall despite conflicting global anchors, rigid door coordinates, rotated fit, rejected length change.");
 }
}
