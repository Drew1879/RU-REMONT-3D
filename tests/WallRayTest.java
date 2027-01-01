package com.ruremont.planner;
public class WallRayTest {
 static void near(double a,double b){if(Math.abs(a-b)>1e-6)throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
  double[][] p={{0,0},{5,0},{5,4},{0,4}};
  WallRay.Hit h=WallRay.hit(p,new double[]{2,1.5,2},new double[]{0,-.5,-1},2.7,-1);
  if(h==null||h.wall!=0)throw new AssertionError("front wall");near(h.x,2);near(h.y,.5);near(h.z,0);
  h=WallRay.hit(p,new double[]{2,1.5,2},new double[]{.5,.25,-1},2.7,0);
  if(h==null||h.wall!=0)throw new AssertionError("same wall");near(h.x,3);near(h.y,2);
  if(WallRay.hit(p,new double[]{2,1.5,2},new double[]{0,0,1},2.7,0)!=null)throw new AssertionError("behind camera");
  if(WallRay.hit(p,new double[]{2,1.5,2},new double[]{0,1,-1},2.7,0)!=null)throw new AssertionError("above wall");
  System.out.println("PASS: wall constrained door ray, locked wall, out of bounds");
 }
}
