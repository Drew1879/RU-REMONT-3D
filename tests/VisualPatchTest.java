package com.ruremont.planner;
import java.util.Random;
public class VisualPatchTest {
 public static void main(String[] args){
  int w=140,h=120;byte[] image=new byte[w*h];Random r=new Random(13);r.nextBytes(image);
  VisualPatch a=VisualPatch.capture(image,w,h,60,55,2);
  if(a==null)throw new AssertionError("texture rejected");
  byte[] moved=new byte[w*h];for(int y=0;y<h-6;y++)for(int x=0;x<w-9;x++)moved[(y+6)*w+x+9]=image[y*w+x];
  VisualPatch.Match m=a.find(moved,w,h,60,55,2,24);
  if(m==null||m.x!=69||m.y!=61)throw new AssertionError("translation not found");
  byte[] flat=new byte[w*h];if(VisualPatch.capture(flat,w,h,60,55,2)!=null)throw new AssertionError("flat accepted");
  if(a.find(flat,w,h,60,55,2,24)!=null)throw new AssertionError("false match");
  if(a.find(moved,w,h,60,55,4,24)!=null)throw new AssertionError("scale restriction");
  // two identical regions must be rejected as ambiguous.
  byte[] twice=new byte[w*h];for(int j=-15;j<=15;j++)for(int i=-15;i<=15;i++){byte v=image[(55+j)*w+60+i];twice[(55+j)*w+39+i]=v;twice[(55+j)*w+81+i]=v;}
  if(a.find(twice,w,h,60,55,2,30)!=null)throw new AssertionError("ambiguous match accepted");
  System.out.println("PASS: photo patch translation, low texture, incompatible scale, ambiguity");
 }
}
