package com.wedding.gallery;
import java.util.*;
public final class Groups {
 public static double cosine(float[] a,float[] b){if(a.length!=b.length)return -1;double dot=0,aa=0,bb=0;for(int i=0;i<a.length;i++){dot+=(double)a[i]*b[i];aa+=(double)a[i]*a[i];bb+=(double)b[i]*b[i];}return aa==0||bb==0?-1:dot/Math.sqrt(aa*bb);}
 public static class Person {public String name;public final float[] embedding;public final Set<String> photos=new LinkedHashSet<>();public String thumbnail;public Person(String n,float[] e){name=n;embedding=e;}}
 public final List<Person> people=new ArrayList<>();
 public Person add(float[] e,String photo,String thumb){Person best=null;double score=0.45;for(Person p:people){if(p.photos.contains(photo))continue;double s=cosine(e,p.embedding);if(s>=score){score=s;best=p;}}if(best==null){best=new Person("Person "+(people.size()+1),e.clone());best.thumbnail=thumb;people.add(best);}best.photos.add(photo);return best;}
 public static Set<String> filter(List<Person> people,boolean all){Set<String> result=new LinkedHashSet<>();boolean first=true;for(Person p:people){if(first||!all)result.addAll(p.photos);else result.retainAll(p.photos);first=false;}return result;}
}
