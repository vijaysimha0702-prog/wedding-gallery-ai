package com.wedding.gallery;
import static org.junit.Assert.*;
import org.junit.Test;
import java.io.File;
import java.util.*;

public class FaceRegroupTest {
 static float[] identity(Random r,int dim){float[] v=new float[dim];for(int i=0;i<dim;i++)v[i]=(float)r.nextGaussian();return v;}
 static float[] around(float[] base,Random r,double noise){float[] v=new float[base.length];for(int i=0;i<v.length;i++)v[i]=(float)(base[i]+noise*r.nextGaussian());return v;}
 static float[] unitVector(float[] v){double s=0;for(float x:v)s+=x*x;s=Math.sqrt(s);float[] u=new float[v.length];for(int i=0;i<v.length;i++)u[i]=(float)(v[i]/s);return u;}
 static float[][] units(List<FaceRegroup.Face> faces){float[][] u=new float[faces.size()][];for(int i=0;i<u.length;i++)u[i]=unitVector(faces.get(i).vector);return u;}
 static List<FaceRegroup.Face> people(int count,int each,double noise,long seed){
  Random r=new Random(seed);List<FaceRegroup.Face> faces=new ArrayList<>();
  for(int p=0;p<count;p++){float[] id=identity(r,64);for(int k=0;k<each;k++)faces.add(new FaceRegroup.Face("p"+p+"-"+k,around(id,r,noise),"t"+p+"-"+k));}
  return faces;
 }
 static int[] photoIds(List<FaceRegroup.Face> faces){int[] ids=new int[faces.size()];Map<String,Integer> m=new HashMap<>();for(int i=0;i<ids.length;i++){Integer id=m.get(faces.get(i).uri);if(id==null){id=m.size();m.put(faces.get(i).uri,id);}ids[i]=id;}return ids;}

 @Test public void separatesThreePeople(){
  List<FaceRegroup.Face> faces=people(3,8,0.5,1);
  List<List<Integer>> c=FaceRegroup.cluster(units(faces),photoIds(faces),FaceRegroup.BALANCED);
  assertEquals(3,c.size());for(List<Integer> g:c)assertEquals(8,g.size());
  for(List<Integer> g:c){int person=g.get(0)/8;for(int i:g)assertEquals(person,i/8);}
 }
 @Test public void neverJoinsTwoFacesFromOnePhoto(){
  Random r=new Random(2);float[] id=identity(r,64);List<FaceRegroup.Face> faces=new ArrayList<>();
  faces.add(new FaceRegroup.Face("same.jpg",id,null));faces.add(new FaceRegroup.Face("same.jpg",id.clone(),null));
  faces.add(new FaceRegroup.Face("b.jpg",around(id,r,0.2),null));faces.add(new FaceRegroup.Face("c.jpg",around(id,r,0.2),null));
  List<List<Integer>> c=FaceRegroup.cluster(units(faces),photoIds(faces),FaceRegroup.BALANCED);
  for(List<Integer> g:c)assertFalse(g.contains(0)&&g.contains(1));
 }
 @Test public void chainOfSimilarFacesIsNotOneGroup(){
  List<FaceRegroup.Face> faces=new ArrayList<>();int n=0;
  for(int deg=0;deg<=180;deg+=15)for(int k=0;k<3;k++)faces.add(new FaceRegroup.Face("f"+(n++),new float[]{(float)Math.cos(Math.toRadians(deg)),(float)Math.sin(Math.toRadians(deg))},null));
  List<List<Integer>> c=FaceRegroup.cluster(units(faces),photoIds(faces),FaceRegroup.BALANCED);
  assertTrue(c.size()>=2);
 }
 @Test public void strictNeverMakesFewerGroupsThanLoose(){
  List<FaceRegroup.Face> faces=people(4,10,0.9,3);
  int strict=FaceRegroup.cluster(units(faces),photoIds(faces),FaceRegroup.STRICT).size();
  int loose=FaceRegroup.cluster(units(faces),photoIds(faces),FaceRegroup.LOOSE).size();
  assertTrue(strict>=loose);
 }
 @Test public void emptyInputGivesNoGroups(){
  assertEquals(0,FaceRegroup.cluster(new float[0][],new int[0],FaceRegroup.BALANCED).size());
  assertEquals(0,FaceRegroup.build(new ArrayList<FaceRegroup.Face>(),FaceRegroup.BALANCED,new ArrayList<Groups.Person>(),new ArrayList<String>()).size());
 }
 @Test public void buildKeepsNamesManualPhotosAndLostPhotos(){
  List<FaceRegroup.Face> faces=people(3,8,0.5,4);
  Groups.Person bride=new Groups.Person("Bride",faces.get(0).vector.clone());
  for(int k=0;k<8;k++)bride.photos.add("p0-"+k);
  bride.photos.add("manual.jpg");bride.removedPhotos.add("p0-7");bride.thumbnail="cover.jpg";
  Groups.Person split=new Groups.Person("Person 99",faces.get(8).vector.clone());
  for(int k=0;k<8;k++)split.photos.add("p1-"+k);
  split.photos.add("lost.jpg");
  Groups.Person ghost=new Groups.Person("Ghost",new float[]{1,0});ghost.photos.add("zzz1");ghost.photos.add("zzz2");
  List<Groups.Person> out=FaceRegroup.build(faces,FaceRegroup.BALANCED,Arrays.asList(bride,split,ghost),Arrays.asList("lost.jpg"));
  Groups.Person b=null,second=null;boolean ghostKept=false;
  for(Groups.Person p:out){if("Bride".equals(p.name))b=p;if(p.photos.contains("p1-0"))second=p;if(p==ghost)ghostKept=true;}
  assertNotNull(b);assertTrue(b.photos.contains("manual.jpg"));assertTrue(b.photos.contains("p0-0"));
  assertFalse(b.photos.contains("p0-7"));assertTrue(b.removedPhotos.contains("p0-7"));assertEquals("cover.jpg",b.thumbnail);
  assertNotNull(second);assertTrue(second.photos.contains("lost.jpg"));assertTrue(ghostKept);
  assertEquals(4,out.size());
  Set<String> names=new HashSet<>();for(Groups.Person p:out)assertTrue(names.add(p.name));
 }
 @Test public void cacheRoundTripAndKeyCheck()throws Exception{
  File f=File.createTempFile("faces",".bin");
  FaceCache c=new FaceCache("k1");
  List<FaceCache.Rec> two=new ArrayList<>();two.add(new FaceCache.Rec(new float[]{1,2,3},new byte[]{9,8,7}));two.add(new FaceCache.Rec(new float[]{4,5,6},null));
  c.put("a",two);c.put("none",new ArrayList<FaceCache.Rec>());c.save(f);
  FaceCache same=FaceCache.load(f,"k1");
  assertEquals(2,same.size());assertTrue(same.has("none"));assertEquals(0,same.get("none").size());
  assertEquals(2,same.get("a").size());assertEquals(5.0,same.get("a").get(1).vector[1],0.0);assertEquals(8,same.get("a").get(0).thumb[1]);assertNull(same.get("a").get(1).thumb);
  assertEquals(0,FaceCache.load(f,"other").size());
  java.nio.file.Files.write(f.toPath(),new byte[]{1,2,3,4,5});
  assertEquals(0,FaceCache.load(f,"k1").size());
  assertEquals(0,FaceCache.load(new File("/nonexistent/x"),"k1").size());
  f.delete();
 }
}
