package com.wedding.gallery;
import java.util.*;
/** Adaptive few-shot retrieval with ranked, unconfirmed human review. */
final class VJTargetMatch {
 static final int NONE=0, REVIEW=1, STRONG=2;
 static final class Result {
  final int decision;final double rank,visual;
  Result(int d,double r,double v){decision=d;rank=r;visual=v;}
 }
 private static double cosine(float[] a,float[] b,int start,int end){
  if(a==null||b==null||a.length!=b.length||start>=end||end>a.length)return -1;
  double ab=0,aa=0,bb=0;for(int i=start;i<end;i++){if(!Float.isFinite(a[i])||!Float.isFinite(b[i]))return -1;ab+=(double)a[i]*b[i];aa+=(double)a[i]*a[i];bb+=(double)b[i]*b[i];}
  return aa>0&&bb>0?Math.max(-1,Math.min(1,ab/Math.sqrt(aa*bb))):-1;
 }
 private static double similarity(float[] a,float[] b){
  if(a==null||b==null||a.length!=b.length||a.length==0)return -1;
  double full=cosine(a,b,0,a.length);
  if(a.length<32||a.length%2!=0)return full;
  int half=a.length/2;double scene=cosine(a,b,0,half),outfit=cosine(a,b,half,a.length);
  if(scene<0||outfit<0)return full;
  return Math.max(full,.40*scene+.60*outfit);
 }
 private static double bestVisual(float[] q,List<float[]> refs){double best=-1;for(float[] r:refs)best=Math.max(best,similarity(q,r));return best;}
 private static double bestColor(float[] q,List<float[]> refs){double best=Double.POSITIVE_INFINITY;if(q==null||q.length!=EventTraining.DIM)return best;for(float[] r:refs)if(r!=null&&r.length==q.length)best=Math.min(best,EventTraining.distance(q,r));return best;}
 private static List<float[]> unique(List<float[]> refs){List<float[]> out=new ArrayList<>();Set<String> seen=new HashSet<>();for(float[] x:refs){if(x==null)continue;String key=Arrays.toString(x);if(seen.add(key))out.add(x);}return out;}
 static final class Profile {
  final String category;final List<float[]> visual,color;
  final Map<String,List<float[]>> visualBank,colorBank;final double strongFloor;
  Profile(String name,List<float[]> v,List<float[]> c,Map<String,List<float[]>> vb,Map<String,List<float[]>> cb){
   category=name;visual=unique(v);color=unique(c);visualBank=vb;colorBank=cb;
   ArrayList<Double> similarities=new ArrayList<>();for(int i=0;i<visual.size();i++){double best=-1;for(int j=0;j<visual.size();j++)if(i!=j)best=Math.max(best,similarity(visual.get(i),visual.get(j)));if(best>=0)similarities.add(best);}
   Collections.sort(similarities);strongFloor=similarities.size()<2?.88:Math.max(.80,Math.min(.88,similarities.get(similarities.size()/2)-.06));
  }
  Result score(float[] vq,float[] cq){
   double v=bestVisual(vq,visual),c=bestColor(cq,color),otherV=-1,otherC=Double.POSITIVE_INFINITY;
   for(String name:EventRules.CATEGORIES)if(!name.equals(category)&&!name.equals(EventRules.UNKNOWN)){
    otherV=Math.max(otherV,bestVisual(vq,visualBank.getOrDefault(name,Collections.emptyList())));
    otherC=Math.min(otherC,bestColor(cq,colorBank.getOrDefault(name,Collections.emptyList())));
   }
   double cs=Double.isFinite(c)?Math.max(0,1-c/.45):0;
   double rank=v>=0?.78*v+.22*cs:Double.isFinite(c)?.65*cs:Double.NEGATIVE_INFINITY;
   boolean conflict=otherV>=.65&&otherV>v+.025;
   boolean colorConflict=otherC+.06<c;
   if(conflict)rank-=.22;
   if(colorConflict)rank-=.06;
   if(!conflict&&visual.size()>=2&&v>=strongFloor&&c<=.22&&v-otherV>=.025&&!colorConflict)return new Result(STRONG,rank,v);
   if(!conflict&&((v>=.72&&c<=.32)||v>=.82||(v<0&&c<=.23&&!colorConflict)))return new Result(REVIEW,rank,v);
   return new Result(NONE,rank,v);
  }
 }
 static int evaluate(String category,float[] visual,float[] color,List<float[]> anchors,List<float[]> colors,Map<String,List<float[]>> visualBank,Map<String,List<float[]>> colorBank){return new Profile(category,anchors,colors,visualBank,colorBank).score(visual,color).decision;}
}
