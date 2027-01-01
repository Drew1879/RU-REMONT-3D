package com.ruremont.planner;
public class FloorDepthGridTest {
 public static void main(String[] args){
  FloorDepthGrid g=new FloorDepthGrid(new double[][]{{3,2},{3,6},{-1,6},{-1,2}});
  float[] p=FloorDepthGrid.unproject(60,40,1000,100,100,50,50);
  if(Math.abs(p[0]-.1)>1e-6||Math.abs(p[1]-.1)>1e-6||p[2]!=-1)throw new AssertionError("unprojection");
  for(int n=0;n<3;n++){
   g.beginFrame();
   for(int i=0;i<10;i++){
    g.add(2.75,.031,2.25,220);
    g.add(2.75,-.080,2.75,240);
    g.add(3.2,.1,2.25,255); // outside
    g.add(2.25,.04,2.25,199); // low confidence
    g.add(2.25,.5,2.75,250); // furniture
   }
   g.finishFrame();
   if(n<2&&!g.cells().isEmpty())throw new AssertionError("premature accepted frame");
  }
  var cells=g.cells();
  if(cells.size()!=2||cells.get(0).mm!=30||cells.get(1).mm!=-80)throw new AssertionError("height or filtering");
  for(int n=0;n<3;n++){g.beginFrame();for(int i=0;i<10;i++)g.add(2.75,-.15,2.25,240);g.finishFrame();}
  if(g.cells().size()!=1)throw new AssertionError("unstable observations retained");
  System.out.println("PASS FloorDepthGrid: projection, rotated contour, confidence, height range, frame quorum, inconsistency.");
 }
}
