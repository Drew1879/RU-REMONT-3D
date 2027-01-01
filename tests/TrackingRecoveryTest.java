package com.ruremont.planner;
public class TrackingRecoveryTest {
    static CornerFit.Result f(double x,double error){return new CornerFit.Result(0,x,0,0,error);}
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        TrackingRecovery r=new TrackingRecovery();
        check(!r.accept(f(0,0)));check(!r.accept(f(.01,0)));check(r.accept(f(.01,0)));
        check(!r.accept(f(0,.221)));check(!r.accept(f(.01,0)));check(!r.accept(f(.01,0)));check(r.accept(f(.01,0)));
        r.lost();check(!r.accept(f(.4,0)));check(!r.accept(f(.4,0)));
        r.reset();check(!r.accept(f(.4,0)));check(!r.accept(f(.41,0)));check(r.accept(f(.4,0)));
        System.out.println("PASS: recovery, conflicting fit, large jump, explicit rebind");
    }
}
