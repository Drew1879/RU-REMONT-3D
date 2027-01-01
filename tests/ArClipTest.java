package com.ruremont.planner;
import java.util.Arrays;
public class ArClipTest {
    private static void require(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        float[] a={-3,0,0,1},b={3,0,0,1};
        float[][] s=ArClip.segment(a,b);require(s!=null&&ArClip.inside(s[0])&&ArClip.inside(s[1]));
        require(Math.abs(s[0][0]+1)<1e-5&&Math.abs(s[1][0]-1)<1e-5);
        require(ArClip.segment(new float[]{3,0,0,1},b)==null);
        require(ArClip.polygon(Arrays.asList(new float[]{-3,-.5f,0,1},new float[]{3,-.5f,0,1},new float[]{0,3,0,1})).stream().allMatch(ArClip::inside));
        require(ArClip.segment(new float[]{0,0,-3,1},new float[]{0,0,0,1})!=null);
        require(ArClip.polygon(Arrays.asList(new float[]{0,0,0,-1},new float[]{0,0,1,-1},new float[]{0,1,1,-1})).isEmpty());
        System.out.println("PASS: clipping viewport, near plane, hidden geometry");
    }
}
