package com.wedding.gallery;
import java.io.*;
import java.util.*;

/** Saves the faces found in each photo, so a photo is scanned only once.
 * A cache made with different scan settings (different key) is ignored. Pure Java. */
final class FaceCache {
 static final class Rec {
  final float[] vector;final byte[] thumb;
  Rec(float[] vector,byte[] thumb){this.vector=vector;this.thumb=thumb;}
 }
 private static final int MAGIC=0x46434331;
 private final String key;
 private final Map<String,List<Rec>> byUri=new HashMap<>();
 FaceCache(String key){this.key=key;}
 synchronized boolean has(String uri){return byUri.containsKey(uri);}
 synchronized List<Rec> get(String uri){return byUri.get(uri);}
 synchronized void put(String uri,List<Rec> faces){byUri.put(uri,new ArrayList<>(faces));}
 synchronized int size(){return byUri.size();}
 /** Returns an empty cache when the file is missing, damaged or made with another key. */
 static FaceCache load(File file,String key){
  FaceCache cache=new FaceCache(key);
  if(file==null||!file.isFile())return cache;
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file),1<<16))){
   if(in.readInt()!=MAGIC||!key.equals(in.readUTF()))return cache;
   int photos=in.readInt();if(photos<0)return new FaceCache(key);
   Map<String,List<Rec>> loaded=new HashMap<>();
   for(int i=0;i<photos;i++){
    String uri=in.readUTF();int count=in.readInt();if(count<0||count>500)return new FaceCache(key);
    List<Rec> list=new ArrayList<>(count);
    for(int j=0;j<count;j++){
     int dim=in.readInt();if(dim<=0||dim>4096)return new FaceCache(key);
     float[] v=new float[dim];for(int k=0;k<dim;k++)v[k]=in.readFloat();
     int len=in.readInt();if(len<0||len>(1<<20))return new FaceCache(key);
     byte[] thumb=null;if(len>0){thumb=new byte[len];in.readFully(thumb);}
     list.add(new Rec(v,thumb));
    }
    loaded.put(uri,list);
   }
   cache.byUri.putAll(loaded);
   return cache;
  }catch(IOException|RuntimeException e){return new FaceCache(key);}
 }
 /** Writes to a temporary file first, so a crash cannot leave a half-written cache. */
 void save(File file) throws IOException{
  File tmp=new File(file.getParentFile(),file.getName()+".tmp");
  Map<String,List<Rec>> copy;synchronized(this){copy=new HashMap<>(byUri);}
  try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp),1<<16))){
   out.writeInt(MAGIC);out.writeUTF(key);out.writeInt(copy.size());
   for(Map.Entry<String,List<Rec>> e:copy.entrySet()){
    out.writeUTF(e.getKey());out.writeInt(e.getValue().size());
    for(Rec r:e.getValue()){
     out.writeInt(r.vector.length);for(float f:r.vector)out.writeFloat(f);
     if(r.thumb==null)out.writeInt(0);else{out.writeInt(r.thumb.length);out.write(r.thumb);}
    }
   }
  }
  if(!tmp.renameTo(file)){if(file.exists()&&!file.delete())throw new IOException("Cannot replace face cache");if(!tmp.renameTo(file))throw new IOException("Cannot save face cache");}
 }
}
