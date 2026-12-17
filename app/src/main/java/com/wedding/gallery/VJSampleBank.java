package com.wedding.gallery;
import java.util.*;

/** Bounded representative feature memory, not a limit on user-labelled photos.
 * Near duplicates do not consume slots once the minimum training set exists.
 * At capacity a novel example can replace its nearest redundant representative.
 * Original photos, their manual labels and sample selections remain separate. */
final class VJSampleBank {
 static final int CAPACITY=128;
 static final double DUPLICATE_DISTANCE=.002;
 private static double distance(float[] a,float[] b,boolean visual){
  if(a.length!=b.length)return Double.POSITIVE_INFINITY;
  if(!visual)return EventTraining.distance(a,b);
  double dot=0,aa=0,bb=0;
  for(int i=0;i<a.length;i++){dot+=(double)a[i]*b[i];aa+=(double)a[i]*a[i];bb+=(double)b[i]*b[i];}
  return aa>0&&bb>0?Math.max(0,1-dot/Math.sqrt(aa*bb)):Double.POSITIVE_INFINITY;
 }
 static boolean add(List<float[]> bank,float[] feature,boolean visual){
  if(feature==null||feature.length==0)return false;
  double norm=0;for(float x:feature){if(!Float.isFinite(x)||(!visual&&x<0))return false;norm+=(double)x*x;}if(norm==0)return false;
  if(!bank.isEmpty()&&bank.get(0).length!=feature.length)return false;
  if(bank.size()<3){bank.add(feature.clone());return true;}
  int closest=-1;double best=Double.POSITIVE_INFINITY;
  for(int i=0;i<bank.size();i++){double d=distance(bank.get(i),feature,visual);if(d<best){best=d;closest=i;}}
  if(best<=DUPLICATE_DISTANCE||closest<0)return false;
  if(bank.size()<CAPACITY){bank.add(feature.clone());return true;}
  double redundancy=Double.POSITIVE_INFINITY;
  for(int i=0;i<bank.size();i++)if(i!=closest)redundancy=Math.min(redundancy,distance(bank.get(closest),bank.get(i),visual));
  if(best>redundancy+DUPLICATE_DISTANCE){bank.set(closest,feature.clone());return true;}
  return false;
 }
}
