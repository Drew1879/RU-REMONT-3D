package com.ruremont.planner;
public class StableHitTest {
  private static void must(boolean condition){if(!condition)throw new AssertionError();}
  public static void main(String[] args){
    StableHit hit=new StableHit();
    must(!hit.update(0,1,0,1,1000));must(!hit.update(0,1.02f,0,1,1299));must(hit.update(0,1.01f,0,1,1300));
    must(!hit.update(0,1.12f,0,1,1301));must(hit.update(0,1.12f,0,1,1601));
    must(!hit.update(1,1.12f,0,1,1602));must(hit.update(1,1.12f,0,1,1902));
    hit.reset();must(!hit.update(1,1.12f,0,1,4000));must(!hit.update(1,Float.NaN,0,1,4400));
    must(!hit.update(1,1.12f,0,1,4500));must(hit.update(1,1.12f,0,1,4800));
    System.out.println("PASS: readiness after hold, motion rejection, stage changes, loss and invalid data.");
  }
}
