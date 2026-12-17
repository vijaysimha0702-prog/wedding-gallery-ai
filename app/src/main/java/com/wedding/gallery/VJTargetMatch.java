package com.wedding.gallery;
import java.util.*;

/** Targeted few-shot matching for newly taught event examples.
 * Single-class matching is possible; colour-only evidence never auto-assigns.
 * Thresholds are conservative starting points, not calibrated probabilities. */
final class VJTargetMatch {
 static final int NONE=0, REVIEW=1, STRONG=2;
 private static double cosine(float[] a,float[] b){
  if(a==null||b==null||a.length!=b.length||a.length==0)return -1;
  double ab=0,aa=0,bb=0;for(int i=0;i<a.length;i++){if(!Float.isFinite(a[i])||!Float.isFinite(b[i]))return -1;ab+=(double)a[i]*b[i];aa+=(double)a[i]*a[i];bb+=(double)b[i]*b[i];}
  return aa>0&&bb>0?ab/Math.sqrt(aa*bb):-1;
 }
 private static double bestVisual(float[] q,List<float[]> refs){double best=-1;for(float[] r:refs)best=Math.max(best,cosine(q,r));return best;}
 private static double bestColor(float[] q,List<float[]> refs){double best=Double.POSITIVE_INFINITY;if(q==null||q.length!=EventTraining.DIM)return best;for(float[] r:refs)if(r!=null&&r.length==q.length)best=Math.min(best,EventTraining.distance(q,r));return best;}
 static int evaluate(String category,float[] visual,float[] color,List<float[]> anchors,List<float[]> colors,Map<String,List<float[]>> visualBank,Map<String,List<float[]>> colorBank){
  double v=bestVisual(visual,anchors),c=bestColor(color,colors),otherV=-1,otherC=Double.POSITIVE_INFINITY;
  for(String name:EventRules.CATEGORIES)if(!name.equals(category)&&!name.equals(EventRules.UNKNOWN)){
   otherV=Math.max(otherV,bestVisual(visual,visualBank.getOrDefault(name,Collections.emptyList())));
   otherC=Math.min(otherC,bestColor(color,colorBank.getOrDefault(name,Collections.emptyList())));
  }
  boolean visualConflict=otherV>=.65&&otherV>v+.025;
  boolean colorConflict=otherC+.04<c;
  if(visualConflict)return NONE;
  // High confidence needs two independent feature types and separation from other known events.
  if(v>=.90&&c<=.16&&v-otherV>=.035&&!colorConflict)return STRONG;
  if(v>=.78&&c<=.27&&!colorConflict)return REVIEW;
  if(v>=.88&&!visualConflict)return REVIEW;
  if(v<0&&c<=.15&&!colorConflict)return REVIEW;
  return NONE;
 }
}
