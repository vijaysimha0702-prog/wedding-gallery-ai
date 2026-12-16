package com.wedding.gallery;
import java.util.*;
public final class Groups {
 public static final int MAX_SAMPLES=16;
 public static double cosine(float[] a,float[] b){if(a.length!=b.length)return -1;double dot=0,aa=0,bb=0;for(int i=0;i<a.length;i++){if(!Float.isFinite(a[i])||!Float.isFinite(b[i]))return -1;dot+=(double)a[i]*b[i];aa+=(double)a[i]*a[i];bb+=(double)b[i]*b[i];}return aa==0||bb==0?-1:dot/Math.sqrt(aa*bb);}
 public static class Person {
  public volatile String name;public final float[] embedding;public final Set<String> photos=new java.util.concurrent.CopyOnWriteArraySet<>();public volatile String thumbnail;public final Set<String> removedPhotos=new java.util.concurrent.CopyOnWriteArraySet<>();
  public final List<float[]> samples=new ArrayList<>();
  public Person(String n,float[] e){name=n;embedding=e;}
  public void remember(float[] e){if(e.length!=embedding.length||cosine(e,e)<0.99||samples.size()>=MAX_SAMPLES)return;if(cosine(e,embedding)>0.98)return;for(float[] x:samples)if(cosine(e,x)>0.98)return;samples.add(e.clone());}
  public double score(float[] e){double anchor=cosine(e,embedding),best=anchor;for(float[] x:samples)best=Math.max(best,cosine(e,x));return 0.9*best+0.1*anchor;}
 }
 public final List<Person> people=new java.util.concurrent.CopyOnWriteArrayList<>();
 public double threshold=0.43;
 public Person add(float[] e,String photo,String thumb){
  if(cosine(e,e)<0.99)throw new IllegalArgumentException("Invalid face embedding");
  Person best=null;double top=-1,second=-1;
  for(Person p:people){if(p.photos.contains(photo))continue;double s=p.score(e);if(s>top){second=top;top=s;best=p;}else if(s>second)second=s;}
  if(best==null||top<threshold||top-second<0.055){int n=people.size()+1;String name;boolean exists;do{name="Person "+n++;exists=false;for(Person p:people)if(p.name.equals(name)){exists=true;break;}}while(exists);best=new Person(name,e.clone());best.thumbnail=thumb;people.add(best);}
  else if(top>=0.60&&cosine(e,best.embedding)>=0.40)best.remember(e);
  best.photos.add(photo);return best;
 }
 public static boolean named(Person p){return !p.name.matches("Person [0-9]+");}
 public static double similarity(Person a,Person b){double best=a.score(b.embedding);for(float[] e:b.samples)best=Math.max(best,a.score(e));return Math.max(best,b.score(a.embedding));}
 public static boolean suggestible(Person a,Person b){return a!=b&&!(named(a)&&named(b)&&!a.name.equalsIgnoreCase(b.name))&&Collections.disjoint(a.photos,b.photos)&&Collections.disjoint(a.removedPhotos,b.photos)&&Collections.disjoint(b.removedPhotos,a.photos);}
 public static final class Candidate {
  public final ArrayList<Person> members=new ArrayList<>();
  public double minimum=1;
  public boolean high=true;
  Candidate(Person p){members.add(p);}
  public Person target(){return members.get(0);}
 }
 // Each member must match every other member: no transitive chain merges.
 // Strong threshold is deliberately conservative and is not a calibrated probability.
 public static List<Candidate> candidates(List<Person> input,boolean strongOnly){
  ArrayList<Person> ordered=new ArrayList<>(input);
  ordered.sort(Comparator.<Person,Boolean>comparing(Groups::named).reversed().thenComparing(Comparator.comparingInt((Person p)->p.photos.size()).reversed()).thenComparing(p->p.name));
  ArrayList<Candidate> clusters=new ArrayList<>();
  for(Person p:ordered){
   Candidate best=null;double bestMin=0;boolean bestHigh=false;
   for(Candidate c:clusters){
    double min=1;boolean high=c.high,ok=true;
    for(Person member:c.members){
     if(!suggestible(p,member)){ok=false;break;}
     double anchor=cosine(p.embedding,member.embedding);
     double score=similarity(p,member);
     if(score<0.60){ok=false;break;}
     high=high&&score>=0.88&&anchor>=0.85;
     min=Math.min(min,score);
     if(strongOnly&&!high){ok=false;break;}
    }
    if(ok&&min>bestMin){best=c;bestMin=min;bestHigh=high;}
   }
   if(best==null)clusters.add(new Candidate(p));else{best.members.add(p);best.minimum=Math.min(best.minimum,bestMin);best.high=bestHigh;}
  }
  clusters.removeIf(c->c.members.size()<2);
  clusters.sort(Comparator.<Candidate,Boolean>comparing(c->c.high).reversed().thenComparing(Comparator.comparingInt((Candidate c)->c.members.size()).reversed()));
  return clusters;
 }
 public void merge(Person target,Person source){if(target==source)return;target.photos.addAll(source.photos);target.removedPhotos.addAll(source.removedPhotos);target.removedPhotos.removeAll(target.photos);target.remember(source.embedding);for(float[] e:source.samples)target.remember(e);people.remove(source);}
 public static Set<String> filter(List<Person> people,boolean all){Set<String> result=new LinkedHashSet<>();boolean first=true;for(Person p:people){if(first||!all)result.addAll(p.photos);else result.retainAll(p.photos);first=false;}return result;}
}
