package com.wedding.gallery;
import android.graphics.Bitmap;
import android.graphics.Color;
final class EventScene {
 // Aggregate coarse HSV histograms of user-labeled example scenes, not images or face templates.
 private static final float[][] PROFILES={
{0.0275f,0.0842f,0.2974f,0.3297f,0.1458f,0.0544f,0.0143f,0.0017f,0.0008f,0.0055f,0.0064f,0.0001f,0.0013f,0.0070f,0.0241f,0.0345f,0.1003f,0.2955f,0.2908f,0.0990f,0.1037f,0.0281f,0.0026f,0.0014f,0.0069f,0.0019f,0.0000f,0.0003f,0.0057f,0.0293f,0.0204f,0.0681f,0.2992f,0.3685f,0.1926f,0.0051f,0.0006f,0.0008f,0.0002f,0.0041f,0.0108f,0.0002f,0.0022f,0.0083f,0.0189f},
{0.0775f,0.0873f,0.2144f,0.4688f,0.1221f,0.0073f,0.0009f,0.0014f,0.0009f,0.0034f,0.0039f,0.0001f,0.0002f,0.0012f,0.0107f,0.1027f,0.1498f,0.2326f,0.3378f,0.1396f,0.0119f,0.0010f,0.0004f,0.0000f,0.0064f,0.0074f,0.0003f,0.0002f,0.0014f,0.0086f,0.0523f,0.0248f,0.1961f,0.5997f,0.1046f,0.0027f,0.0009f,0.0024f,0.0017f,0.0005f,0.0003f,0.0000f,0.0003f,0.0009f,0.0128f},
{0.0833f,0.1691f,0.1292f,0.3997f,0.2106f,0.0007f,0.0000f,0.0000f,0.0003f,0.0006f,0.0000f,0.0000f,0.0000f,0.0000f,0.0064f,0.0541f,0.1840f,0.2008f,0.2422f,0.3168f,0.0003f,0.0000f,0.0000f,0.0006f,0.0012f,0.0000f,0.0000f,0.0000f,0.0000f,0.0000f,0.1126f,0.1542f,0.0576f,0.5573f,0.1045f,0.0012f,0.0000f,0.0000f,0.0000f,0.0000f,0.0000f,0.0000f,0.0000f,0.0000f,0.0127f},
{0.3709f,0.0835f,0.1210f,0.2853f,0.0680f,0.0179f,0.0017f,0.0005f,0.0000f,0.0035f,0.0007f,0.0003f,0.0000f,0.0024f,0.0442f,0.4552f,0.0581f,0.1002f,0.2406f,0.0906f,0.0216f,0.0012f,0.0003f,0.0000f,0.0049f,0.0008f,0.0000f,0.0000f,0.0048f,0.0217f,0.2865f,0.1090f,0.1419f,0.3301f,0.0455f,0.0142f,0.0022f,0.0007f,0.0000f,0.0020f,0.0007f,0.0006f,0.0000f,0.0000f,0.0667f}};
 static float[] signature(Bitmap b){
  float[] h=new float[45],hsv=new float[3];
  int side=Math.min(b.getWidth(),b.getHeight()),left=(b.getWidth()-side)/2,top=(b.getHeight()-side)/2;
  for(int y=0;y<48;y++)for(int x=0;x<48;x++){
   Color.colorToHSV(b.getPixel(left+Math.min(side-1,(2*x+1)*side/96),top+Math.min(side-1,(2*y+1)*side/96)),hsv);
   int bin=hsv[2]<.20f?0:hsv[1]<.20f?(hsv[2]<.55f?1:2):3+Math.min(11,(int)(hsv[0]/30));
   h[bin]+=1f/2304;h[bin+(y<24?15:30)]+=1f/1152;
  }
  return h;
 }
 static double distance(float[] a,float[] b){double d=0;for(int i=0;i<45;i++){double v=Math.sqrt(a[i])-Math.sqrt(b[i]);d+=v*v*(i<15?.65:.175);}return Math.sqrt(d/2);}
 static String match(Bitmap b,String semantic){
  float[] f=signature(b);double[] d={distance(f,PROFILES[0]),distance(f,PROFILES[1]),Math.min(distance(f,PROFILES[2]),distance(f,PROFILES[3]))};
  int best=0;for(int i=1;i<3;i++)if(d[i]<d[best])best=i;
  double runner=Double.POSITIVE_INFINITY;for(int i=0;i<3;i++)if(i!=best)runner=Math.min(runner,d[i]);
  String scene=EventRules.CATEGORIES[best];boolean strong=d[best]<=.19&&runner-d[best]>=.06;
  if(semantic.equals(scene))return scene;
  if(!semantic.equals(EventRules.UNKNOWN))return strong?EventRules.UNKNOWN:semantic;
  return strong?scene:EventRules.UNKNOWN;
 }
}
