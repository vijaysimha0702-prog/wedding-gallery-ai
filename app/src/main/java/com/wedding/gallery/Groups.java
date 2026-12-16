package com.wedding.gallery;
import java.util.*;
public final class Groups {
 public static final int MAX_SAMPLES=8;
 public static double cosine(float[] a,float[] b){if(a.length!=b.length)return -1;double dot=0,aa=0,bb=0;for(int i=0;i<a.length;i++){if(!Float.isFinite(a[i])||!Float.isFinite(b[i]))return -1;dot+=(double)a[i]*b[i];aa+=(double)a[i]*a[i];bb+=(double)b[i]*b[i];}return aa==0||bb==0?-1:dot/Math.sqrt(aa*bb);}
 public static class Person {
  public volatile String name;public final float[] embedding;public final Set<String> photos=new java.util.concurrent.CopyOnWriteArraySet<>();public volatile String thumbnail;public final Set<String> removedPhotos=new java.util.concurrent.CopyOnWriteArraySet<>();
  public final List<float[]> samples=new ArrayList<>();
  public Person(String n,float[] e){name=n;embedding=e;}
  public void remember(float[] e){if(e.length!=embedding.length||cosine(e,e)<0.99||samples.size()>=MAX_SAMPLES)return;if(cosine(e,embedding)>0.98)return;for(float[] x:samples)if(cosine(e,x)>0.98)return;samples.add(e.clone());}
  public double score(float[] e){double anchor=cosine(e,embedding),best=anchor;for(float[] x:samples)best=Math.max(best,cosine(e,x));return 0.8*best+0.2*anchor;}
 }
 public final List<Person> people=new java.util.concurrent.CopyOnWriteArrayList<>();
 public double threshold=0.43;
 public Person add(float[] e,String photo,String thumb){
  if(cosine(e,e)<0.99)throw new IllegalArgumentException("Invalid face embedding");
  Person best=null;double top=-1,second=-1;
  for(Person p:people){if(p.photos.contains(photo))continue;double s=p.score(e);if(s>top){second=top;top=s;best=p;}else if(s>second)second=s;}
  if(best==null||top<threshold||top-second<0.055){int n=people.size()+1;String name;boolean exists;do{name="Person "+n++;exists=false;for(Person p:people)if(p.name.equals(name)){exists=true;break;}}while(exists);best=new Person(name,e.clone());best.thumbnail=thumb;people.add(best);}
  else if(top>=0.58&&cosine(e,best.embedding)>=0.45)best.remember(e);
  best.photos.add(photo);return best;
 }
 public void merge(Person target,Person source){if(target==source)return;for(String photo:source.photos)if(!target.removedPhotos.contains(photo))target.photos.add(photo);for(String photo:source.removedPhotos)if(!target.photos.contains(photo))target.removedPhotos.add(photo);if(target.thumbnail==null)target.thumbnail=source.thumbnail;target.remember(source.embedding);for(float[] e:source.samples)target.remember(e);people.remove(source);}
 public static boolean named(Person p){return p.name!=null&&!p.name.matches("Person [0-9]+");}
 public static final class Suggestion {
  public final Person a,b;public final double score,support;
  Suggestion(Person a,Person b,double score,double support){this.a=a;this.b=b;this.score=score;this.support=support;}
 }
 // Shared photo membership is a conservative conflict: two people may appear together.
 static boolean conflicts(Person a,Person b){return !Collections.disjoint(a.photos,b.photos)||!Collections.disjoint(a.removedPhotos,b.photos)||!Collections.disjoint(b.removedPhotos,a.photos);}
 static double[] compare(Person a,Person b){double anchor=cosine(a.embedding,b.embedding);double best=anchor,reverse=anchor;
  for(float[] x:a.samples)best=Math.max(best,cosine(x,b.embedding));
  for(float[] y:b.samples)reverse=Math.max(reverse,cosine(a.embedding,y));
  double cross=Math.max(best,reverse);
  for(float[] x:a.samples)for(float[] y:b.samples)cross=Math.max(cross,cosine(x,y));
  return new double[]{cross,Math.min(best,reverse)};
 }
 public List<Suggestion> suggestions(int limit){List<Person> snapshot=new ArrayList<>(people);PriorityQueue<Suggestion> top=new PriorityQueue<>(Comparator.comparingDouble(x->x.score));for(int i=0;i<snapshot.size();i++){Person a=snapshot.get(i);for(int j=i+1;j<snapshot.size();j++){Person b=snapshot.get(j);double anchor=cosine(a.embedding,b.embedding);if(anchor<0.30||conflicts(a,b))continue;double[] evidence=compare(a,b);if(evidence[0]<0.55||evidence[1]<0.40)continue;Suggestion candidate=new Suggestion(a,b,evidence[0],evidence[1]);if(top.size()<limit)top.add(candidate);else if(candidate.score>top.peek().score){top.poll();top.add(candidate);}}}ArrayList<Suggestion> result=new ArrayList<>(top);result.sort((x,y)->Double.compare(y.score,x.score));return result;}
 public int consolidateStrong(){List<Suggestion> candidates=suggestions(Math.max(1,people.size()*2));Map<Person,Suggestion> best=new IdentityHashMap<>();Map<Person,Double> second=new IdentityHashMap<>();for(Suggestion s:candidates){for(Person p:new Person[]{s.a,s.b}){if(!best.containsKey(p))best.put(p,s);else if(!second.containsKey(p))second.put(p,s.score);}}int count=0;Set<Person> used=Collections.newSetFromMap(new IdentityHashMap<>());for(Suggestion s:candidates){if(s.score<0.82||s.support<0.68||best.get(s.a)!=s||best.get(s.b)!=s||s.score-second.getOrDefault(s.a,0d)<0.045||s.score-second.getOrDefault(s.b,0d)<0.045||used.contains(s.a)||used.contains(s.b)||conflicts(s.a,s.b)||!s.a.removedPhotos.isEmpty()||!s.b.removedPhotos.isEmpty()||(named(s.a)&&named(s.b)))continue;Person target=named(s.a)?s.a:named(s.b)?s.b:s.a.photos.size()>=s.b.photos.size()?s.a:s.b;Person source=target==s.a?s.b:s.a;merge(target,source);used.add(s.a);used.add(s.b);count++;}return count;}
 public static Set<String> filter(List<Person> people,boolean all){Set<String> result=new LinkedHashSet<>();boolean first=true;for(Person p:people){if(first||!all)result.addAll(p.photos);else result.retainAll(p.photos);first=false;}return result;}
}
