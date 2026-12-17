package com.wedding.gallery;
import android.graphics.Bitmap;
import android.graphics.Color;
import java.util.*;
import org.json.*;
final class EventTraining {
 static final int DIM=90, MAX=VJSampleBank.CAPACITY;
 final Map<String,List<float[]>> references=new LinkedHashMap<>();
 final Map<String,List<float[]>> visualReferences=new LinkedHashMap<>();
 static float[] features(Bitmap b){
  float[] f=new float[DIM],hsv=new float[3];int w=b.getWidth(),h=b.getHeight();
  // Full scene, central torso region, and lower central clothing region.
  for(int region=0;region<3;region++){
   float x0=region==0?0:.20f,x1=region==0?1:.80f,y0=region==0?0:region==1?.28f:.50f,y1=region==0?1:region==1?.76f:.96f;
   for(int y=0;y<40;y++)for(int x=0;x<40;x++){
    int px=Math.min(w-1,(int)((x0+(x1-x0)*(x+.5f)/40)*w)),py=Math.min(h-1,(int)((y0+(y1-y0)*(y+.5f)/40)*h));
    Color.colorToHSV(b.getPixel(px,py),hsv);
    int bin=hsv[2]<.19f?0:hsv[1]<.20f?(hsv[2]<.52f?1:2):3+Math.min(23,(int)(hsv[0]/15));
    int tone=27+Math.min(2,(int)(hsv[2]*3));
    f[region*30+bin]+=.8f/1600;f[region*30+tone]+=.2f/1600;
   }
  }return f;
 }
 static double distance(float[] a,float[] b){
  double d=0;for(int i=0;i<DIM;i++){double diff=Math.sqrt(a[i])-Math.sqrt(b[i]);d+=diff*diff*(i<30?.30:i<60?.45:.25);}return Math.sqrt(d/2);
 }
 boolean ready(){int n=0;for(List<float[]> values:references.values())if(values.size()>=3)n++;return n>=2;}
 String predict(Bitmap bitmap){return predict(features(bitmap));}
 String predict(float[] f){
  if(!ready())return EventRules.UNKNOWN;
  String best=EventRules.UNKNOWN;double first=Double.POSITIVE_INFINITY,second=Double.POSITIVE_INFINITY;
  for(String category:EventRules.CATEGORIES){List<float[]> samples=references.get(category);if(samples==null||samples.size()<3||category.equals(EventRules.UNKNOWN))continue;
   double[] distances=new double[samples.size()];for(int i=0;i<distances.length;i++)distances[i]=distance(f,samples.get(i));Arrays.sort(distances);
   double score=.50*distances[0]+.30*distances[1]+.20*distances[2];
   if(score<first){second=first;first=score;best=category;}else second=Math.min(second,score);
  }
  return first<=.25&&second-first>=.045?best:EventRules.UNKNOWN;
 }
 boolean visualReady(){int n=0;for(String category:EventRules.CATEGORIES)if(!EventRules.UNKNOWN.equals(category)&&visualReferences.getOrDefault(category,Collections.emptyList()).size()>=3)n++;return n>=2;}
 String predictVisual(float[] f){
  if(!visualReady())return EventRules.UNKNOWN;
  String best=EventRules.UNKNOWN;double first=-1,second=-1;
  for(String category:EventRules.CATEGORIES){List<float[]> refs=visualReferences.get(category);if(EventRules.UNKNOWN.equals(category)||refs==null||refs.size()<3)continue;
   double[] scores=new double[refs.size()];for(int i=0;i<refs.size();i++)scores[i]=Groups.cosine(f,refs.get(i));Arrays.sort(scores);
   int n=scores.length;double score=.50*scores[n-1]+.30*scores[n-2]+.20*scores[n-3];
   if(score>first){second=first;first=score;best=category;}else second=Math.max(second,score);
  }
  return first>=.58&&first-second>=.045?best:EventRules.UNKNOWN;
 }
 JSONObject json()throws JSONException{JSONObject o=new JSONObject();for(Map.Entry<String,List<float[]>> entry:references.entrySet()){JSONArray list=new JSONArray();for(float[] f:entry.getValue()){JSONArray row=new JSONArray();for(float v:f)row.put((double)v);list.put(row);}o.put(entry.getKey(),list);}JSONObject visual=new JSONObject();for(Map.Entry<String,List<float[]>> entry:visualReferences.entrySet()){JSONArray list=new JSONArray();for(float[] f:entry.getValue()){JSONArray row=new JSONArray();for(float v:f)row.put((double)v);list.put(row);}visual.put(entry.getKey(),list);}o.put("mobilenet-v3-small-v1",visual);return o;}
 static EventTraining parse(JSONObject o)throws JSONException{EventTraining t=new EventTraining();if(o==null)return t;for(String category:EventRules.CATEGORIES){if(category.equals(EventRules.UNKNOWN))continue;JSONArray list=o.optJSONArray(category);if(list==null)continue;ArrayList<float[]> refs=new ArrayList<>();for(int i=0;i<Math.min(MAX,list.length());i++){JSONArray row=list.getJSONArray(i);if(row.length()!=DIM)continue;float[] f=new float[DIM];boolean ok=true;for(int j=0;j<DIM;j++){double v=row.getDouble(j);if(!Double.isFinite(v)||v<0||v>1){ok=false;break;}f[j]=(float)v;}if(ok)refs.add(f);}t.references.put(category,refs);}JSONObject visual=o.optJSONObject("mobilenet-v3-small-v1");if(visual!=null)for(String category:EventRules.CATEGORIES){if(EventRules.UNKNOWN.equals(category))continue;JSONArray rows=visual.optJSONArray(category);if(rows==null)continue;ArrayList<float[]> refs=new ArrayList<>();for(int i=0;i<Math.min(MAX,rows.length());i++){JSONArray row=rows.optJSONArray(i);if(row==null||row.length()<32||row.length()>8192)continue;float[] f=new float[row.length()];boolean ok=true;for(int j=0;j<f.length;j++){double value=row.optDouble(j,Double.NaN);if(!Double.isFinite(value)||Math.abs(value)>1.01){ok=false;break;}f[j]=(float)value;}if(ok&&Groups.cosine(f,f)>.99)refs.add(f);}t.visualReferences.put(category,refs);}return t;}
}
