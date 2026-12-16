package com.wedding.gallery;
import ai.onnxruntime.*;
import android.content.Context;
import android.net.Uri;
import android.graphics.*;
import java.io.*;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.*;

/** YOLOX-Nano (official Apache-2.0 COCO export): person boxes for outfit embeddings. */
final class YoloPerson implements AutoCloseable {
 static final String SOURCE="https://huggingface.co/inference4j/yolox-nano/blob/main/model.onnx";
 static final String HASH="c789161ed43c8269fcd4e67c67eeeb4e80c622da2eb296a20bc6007bd18a0b7d";
 static final int SIZE=416;
 private final OrtEnvironment env=OrtEnvironment.getEnvironment();
 private final OrtSession session;
 static File file(Context c){File d=new File(c.getFilesDir(),"optional-models");d.mkdirs();return new File(d,"yolox-nano-"+HASH.substring(0,12)+".onnx");}
 YoloPerson(File f)throws Exception{try(OrtSession.SessionOptions o=new OrtSession.SessionOptions()){o.setIntraOpNumThreads(2);o.setInterOpNumThreads(1);session=env.createSession(f.getAbsolutePath(),o);}if(!session.getInputNames().contains("images")||!session.getOutputNames().contains("output")){session.close();throw new IOException("Unexpected YOLOX graph");}}
 static void install(Context c,Uri uri)throws Exception{
  File dst=file(c),tmp=File.createTempFile("yolox-",".partial",dst.getParentFile());
  try{MessageDigest digest=MessageDigest.getInstance("SHA-256");try(InputStream in=c.getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(tmp)){if(in==null)throw new IOException("Cannot open file");byte[] buffer=new byte[65536];int n;long total=0;while((n=in.read(buffer))!=-1){total+=n;if(total>8*1024*1024)throw new IOException("Unexpected model size");digest.update(buffer,0,n);out.write(buffer,0,n);}out.getFD().sync();}
   StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));if(!HASH.equals(hex.toString()))throw new IOException("YOLOX checksum mismatch");
   try(YoloPerson model=new YoloPerson(tmp)){Bitmap sample=Bitmap.createBitmap(SIZE,SIZE,Bitmap.Config.ARGB_8888);try{model.detect(sample);}finally{sample.recycle();}}
   Files.move(tmp.toPath(),dst.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
  }finally{tmp.delete();}
 }
 static final class Box {final RectF rect;final float score;Box(RectF rect,float score){this.rect=rect;this.score=score;}}
 List<Box> detect(Bitmap photo)throws Exception{
  float scale=Math.min((float)SIZE/photo.getWidth(),(float)SIZE/photo.getHeight());int w=Math.max(1,(int)(photo.getWidth()*scale)),h=Math.max(1,(int)(photo.getHeight()*scale));
  Bitmap resized=Bitmap.createScaledBitmap(photo,w,h,true);
  int n=SIZE*SIZE;float[] data=new float[3*n];Arrays.fill(data,114f);
  try{int[] pixels=new int[w*h];resized.getPixels(pixels,0,w,0,0,w,h);for(int y=0;y<h;y++)for(int x=0;x<w;x++){int p=pixels[y*w+x],i=y*SIZE+x;data[i]=Color.blue(p);data[n+i]=Color.green(p);data[2*n+i]=Color.red(p);}}
  finally{if(resized!=photo)resized.recycle();}
  ArrayList<Box> proposals=new ArrayList<>();
  try(OnnxTensor tensor=OnnxTensor.createTensor(env,FloatBuffer.wrap(data),new long[]{1,3,SIZE,SIZE});OrtSession.Result result=session.run(Collections.singletonMap("images",tensor))){
   Object output=result.get("output").orElseThrow(()->new IOException("Missing YOLOX output")).getValue();
   if(!(output instanceof float[][][])||((float[][][])output).length!=1||((float[][][])output)[0].length!=3549)throw new IOException("Unexpected YOLOX tensor shape");
   float[][] rows=((float[][][])output)[0];int i=0;
   for(int stride:new int[]{8,16,32})for(int y=0;y<SIZE/stride;y++)for(int x=0;x<SIZE/stride;x++){
    float[] row=rows[i++];if(row.length!=85)throw new IOException("Unexpected YOLOX row size");
    float score=row[4]*row[5];if(!Float.isFinite(score)||score<.4f)continue;
    int best=5;for(int k=6;k<85;k++)if(row[k]>row[best])best=k;if(best!=5)continue;
    double cx=(row[0]+x)*stride,cy=(row[1]+y)*stride,bw=Math.exp(row[2])*stride,bh=Math.exp(row[3])*stride;
    if(!Double.isFinite(cx+cy+bw+bh))continue;
    RectF box=new RectF((float)Math.max(0,(cx-bw/2)/scale),(float)Math.max(0,(cy-bh/2)/scale),(float)Math.min(photo.getWidth(),(cx+bw/2)/scale),(float)Math.min(photo.getHeight(),(cy+bh/2)/scale));
    if(box.width()>=24&&box.height()>=40)proposals.add(new Box(box,score));
   }
  }
  proposals.sort((a,b)->Float.compare(b.score,a.score));ArrayList<Box> kept=new ArrayList<>();for(Box b:proposals){boolean overlap=false;for(Box a:kept)if(iou(a.rect,b.rect)>.45){overlap=true;break;}if(!overlap){kept.add(b);if(kept.size()==30)break;}}return kept;
 }
 static double iou(RectF a,RectF b){double intersection=Math.max(0,Math.min(a.right,b.right)-Math.max(a.left,b.left))*Math.max(0,Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top));return intersection/Math.max(1e-6,a.width()*a.height()+b.width()*b.height()-intersection);}
 /** Fixed dimension for an entire run; pool up to 3 prominent torso crops, with scene fallback. */
 float[] eventFeatures(Bitmap b,MobileClipEvent clip)throws Exception{
  float[] scene=clip.features(b);List<Box> boxes=detect(b);
  boxes.sort((a,z)->Double.compare(z.score*z.rect.width()*z.rect.height(),a.score*a.rect.width()*a.rect.height()));
  float[] outfit=new float[scene.length];int n=0;
  for(Box box:boxes){RectF r=box.rect;int l=Math.max(0,(int)r.left),t=Math.max(0,(int)(r.top+.25f*r.height())),right=Math.min(b.getWidth(),(int)Math.ceil(r.right)),bottom=Math.min(b.getHeight(),(int)Math.ceil(r.top+.9f*r.height()));
   if(right-l<20||bottom-t<20)continue;
   Bitmap crop=Bitmap.createBitmap(b,l,t,right-l,bottom-t);try{float[] vec=clip.features(crop);for(int j=0;j<outfit.length;j++)outfit[j]+=vec[j];n++;}finally{if(crop!=b)crop.recycle();}if(n==3)break;
  }
  double norm=0;for(float v:outfit)norm+=v*v;if(n==0||norm<1e-9){outfit=scene;norm=1;}
  float[] combined=new float[scene.length*2];for(int j=0;j<scene.length;j++){combined[j]=scene[j]*(float)Math.sqrt(.70);combined[j+scene.length]=outfit[j]*(float)Math.sqrt(.30/norm);}return combined;
 }
 @Override public void close()throws OrtException{session.close();}
}
