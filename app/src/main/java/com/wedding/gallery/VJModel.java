package com.wedding.gallery;

import java.util.*;

/** VJ AI v1: a local, class-balanced softmax head trained on the user's
 * normalized MobileNet scene/outfit embeddings. No network or SDK required.
 * The immutable head is reconstructed from the persisted labelled references
 * once per scan; no automatic predictions are fed back into training. */
final class VJModel {
 private final String[] categories;
 private final float[][][] samples;
 private final double[][] weights;
 private final int dim;
 private VJModel(String[] c,float[][][] s,double[][] w,int d){categories=c;samples=s;weights=w;dim=d;}
 int categoryCount(){return categories.length;}
 private static float[] unit(float[] v,int d){
  if(v==null||v.length!=d||d==0)return null;
  double sum=0;for(float x:v){if(!Float.isFinite(x))return null;sum+=(double)x*x;}
  if(sum<1e-12)return null;
  float[] u=v.clone();double scale=1/Math.sqrt(sum);for(int i=0;i<d;i++)u[i]*=scale;return u;
 }
 static VJModel train(Map<String,List<float[]>> refs){
  // Pick the most common valid embedding dimension; never mix encoder versions.
  Map<Integer,Integer> dims=new TreeMap<>();
  for(String c:EventRules.CATEGORIES){if(c.equals(EventRules.UNKNOWN))continue;for(float[] a:refs.getOrDefault(c,Collections.emptyList()))if(a!=null&&a.length>0&&a.length<=8192&&unit(a,a.length)!=null)dims.merge(a.length,1,Integer::sum);}
  int d=0,count=0;for(Map.Entry<Integer,Integer> e:dims.entrySet())if(e.getValue()>count){d=e.getKey();count=e.getValue();}
  ArrayList<String> names=new ArrayList<>();ArrayList<float[][]> groups=new ArrayList<>();
  for(String c:EventRules.CATEGORIES){if(c.equals(EventRules.UNKNOWN))continue;ArrayList<float[]> good=new ArrayList<>();for(float[] a:refs.getOrDefault(c,Collections.emptyList())){float[] u=unit(a,d);if(u!=null)good.add(u);}if(good.size()>=3){names.add(c);groups.add(good.toArray(new float[0][]));}}
  String[] cats=names.toArray(new String[0]);float[][][] s=groups.toArray(new float[0][][]);int k=cats.length;
  double[][] w=new double[k][d+1];
  if(k<2)return new VJModel(cats,s,w,d);
  // Full-batch gradient descent, equal weight per event, L2 regularization.
  for(int epoch=0;epoch<64;epoch++){
   double[][] g=new double[k][d+1];
   for(int label=0;label<k;label++)for(float[] x:s[label]){
    double[] p=probabilities(w,x);double scale=1.0/(k*s[label].length);
    for(int j=0;j<k;j++){double err=(p[j]-(j==label?1:0))*scale;for(int i=0;i<d;i++)g[j][i]+=err*x[i];g[j][d]+=err;}
   }
   for(int j=0;j<k;j++){for(int i=0;i<d;i++)w[j][i]-=1.2*(g[j][i]+.025*w[j][i]);w[j][d]-=1.2*g[j][d];}
  }
  return new VJModel(cats,s,w,d);
 }
 private static double[] probabilities(double[][] w,float[] x){
  double[] p=new double[w.length];double max=Double.NEGATIVE_INFINITY;
  for(int j=0;j<w.length;j++){double z=w[j][x.length];for(int i=0;i<x.length;i++)z+=w[j][i]*x[i];p[j]=z;max=Math.max(max,z);}
  double total=0;for(int j=0;j<p.length;j++){p[j]=Math.exp(p[j]-max);total+=p[j];}for(int j=0;j<p.length;j++)p[j]/=total;return p;
 }
 String predict(float[] vector){
  float[] x=unit(vector,dim);if(x==null||categories.length<2)return EventRules.UNKNOWN;
  double[] p=probabilities(weights,x),near=new double[categories.length];
  int best=0,neighbor=0;for(int j=0;j<categories.length;j++){
   double first=-1,second=-1;for(float[] a:samples[j]){double dot=0;for(int i=0;i<dim;i++)dot+=(double)x[i]*a[i];if(dot>first){second=first;first=dot;}else if(dot>second)second=dot;}
   near[j]=.7*first+.3*second;if(p[j]>p[best])best=j;if(near[j]>near[neighbor])neighbor=j;
  }
  double runner=0,other=-1;for(int j=0;j<categories.length;j++)if(j!=best){runner=Math.max(runner,p[j]);other=Math.max(other,near[j]);}
  // Probabilities are uncalibrated; require independent nearest-example agreement
  // and absolute similarity to reject novel or ambiguous photos.
  return best==neighbor&&p[best]>=Math.max(.55,1.0/categories.length+.18)&&p[best]-runner>=.18&&near[best]>=.55&&near[best]-other>=.025?categories[best]:EventRules.UNKNOWN;
 }
 static String combine(String personal,String visual,String color,int trainedCategories){
  String u=EventRules.UNKNOWN;
  if(!personal.equals(u)&&!visual.equals(u)&&!personal.equals(visual))return u;
  if(!personal.equals(u)&&(personal.equals(visual)||personal.equals(color)||trainedCategories==4))return personal;
  if(!visual.equals(u))return visual;
  // A color-only prediction must not override an ambiguous neural result.
  return u;
 }
}
