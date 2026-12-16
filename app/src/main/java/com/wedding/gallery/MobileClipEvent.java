package com.wedding.gallery;
import ai.onnxruntime.*;
import android.content.Context;
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.Color;
import java.io.*;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.*;

/** Independent, opt-in SigLIP2-base-patch16-224 (Apache-2.0) vision encoder; existing MobileNet training is never overwritten. */
final class MobileClipEvent implements AutoCloseable {
 static final String SOURCE="https://huggingface.co/onnx-community/siglip2-base-patch16-224-ONNX/resolve/ba1f3b0843f24bc5417d38e19c37b287d719b2f4/onnx/vision_model_quantized.onnx";
 static final String SHA256="5f2b401c1a4fc095702a5d45348e17ad46c4f87064085365b43c6e8eaa5c0070";
 static final int SIZE=224,DIM=768;
 private final OrtEnvironment env=OrtEnvironment.getEnvironment();
 private final OrtSession session;
 static File file(Context c){File dir=new File(c.getFilesDir(),"optional-models");dir.mkdirs();return new File(dir,"siglip2-base-int8-"+SHA256.substring(0,12)+".onnx");}
 MobileClipEvent(File file)throws OrtException,IOException{
  try(OrtSession.SessionOptions opts=new OrtSession.SessionOptions()){
   opts.setIntraOpNumThreads(2);opts.setInterOpNumThreads(1);
   session=env.createSession(file.getAbsolutePath(),opts);
  }
  if(!session.getInputNames().contains("pixel_values")||!session.getOutputNames().contains("image_embeds")){session.close();throw new IOException("Unexpected SigLIP2 input or output");}
 }
 static void install(Context c,Uri uri)throws Exception{installStream(c,c.getContentResolver().openInputStream(uri));}
 static void download(Context c)throws Exception{
  java.net.HttpURLConnection connection=(java.net.HttpURLConnection)new java.net.URL(SOURCE).openConnection();
  connection.setConnectTimeout(20000);connection.setReadTimeout(60000);connection.setInstanceFollowRedirects(true);
  try{if(connection.getResponseCode()!=200)throw new IOException("Download HTTP "+connection.getResponseCode());installStream(c,connection.getInputStream());}finally{connection.disconnect();}
 }
 private static void installStream(Context c,InputStream source)throws Exception{
  File dst=file(c),tmp=File.createTempFile("siglip2-",".partial",dst.getParentFile());
  try{
   MessageDigest digest=MessageDigest.getInstance("SHA-256");
   try(InputStream in=source;FileOutputStream out=new FileOutputStream(tmp)){
    if(in==null)throw new IOException("Cannot open selected file");
    byte[] buf=new byte[65536];int n;long total=0;
    while((n=in.read(buf))!=-1){total+=n;if(total>180L*1024*1024)throw new IOException("Unexpected file size");digest.update(buf,0,n);out.write(buf,0,n);}
    out.getFD().sync();
   }
   StringBuilder actual=new StringBuilder();for(byte b:digest.digest())actual.append(String.format(Locale.ROOT,"%02x",b&255));
   if(!SHA256.equals(actual.toString()))throw new IOException("Checksum mismatch: choose the exact supported SigLIP2 quantized vision model");
   try(MobileClipEvent model=new MobileClipEvent(tmp)){
    Bitmap test=Bitmap.createBitmap(SIZE,SIZE,Bitmap.Config.ARGB_8888);
    try{test.eraseColor(Color.rgb(120,150,180));model.features(test);}finally{test.recycle();}
   }
   Files.move(tmp.toPath(),dst.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
  }finally{tmp.delete();}
 }
 float[] features(Bitmap bitmap)throws Exception{
  Bitmap crop=bitmap;
  Bitmap scaled=Bitmap.createScaledBitmap(crop,SIZE,SIZE,true);
  try{
   int count=SIZE*SIZE;int[] rgb=new int[count];scaled.getPixels(rgb,0,SIZE,0,0,SIZE,SIZE);
   float[] chw=new float[3*count];for(int i=0;i<count;i++){int p=rgb[i];chw[i]=Color.red(p)/127.5f-1f;chw[count+i]=Color.green(p)/127.5f-1f;chw[2*count+i]=Color.blue(p)/127.5f-1f;}
   try(OnnxTensor input=OnnxTensor.createTensor(env,FloatBuffer.wrap(chw),new long[]{1,3,SIZE,SIZE});OrtSession.Result output=session.run(Collections.singletonMap("pixel_values",input))){
    Object value=output.get("image_embeds").orElseThrow(()->new IOException("Embedding output missing")).getValue();
    if(!(value instanceof float[][])||((float[][])value).length!=1||((float[][])value)[0].length!=DIM)throw new IOException("Unexpected embedding shape");
    float[] vector=((float[][])value)[0].clone();double norm=0;for(float v:vector){if(!Float.isFinite(v))throw new IOException("Invalid embedding");norm+=v*v;}
    if(norm<1e-12)throw new IOException("Empty embedding");float scale=(float)(1/Math.sqrt(norm));for(int i=0;i<vector.length;i++)vector[i]*=scale;return vector;
   }
  }finally{if(scaled!=crop&&scaled!=bitmap)scaled.recycle();if(crop!=bitmap)crop.recycle();}
 }
 static final class Sample {
  final String uri,category;final float[] vector;
  Sample(String uri,String category,float[] vector){this.uri=uri;this.category=category;this.vector=vector;}
 }
 static String predict(float[] vector,List<Sample> references,String exclude){
  Map<String,List<Double>> byEvent=new LinkedHashMap<>();
  for(Sample s:references){if(s.uri.equals(exclude)||s.vector.length!=vector.length)continue;double similarity=0;for(int i=0;i<vector.length;i++)similarity+=vector[i]*s.vector[i];byEvent.computeIfAbsent(s.category,k->new ArrayList<>()).add(similarity);}
  String best=EventRules.UNKNOWN;double first=-2,second=-2;int eligible=0;
  for(Map.Entry<String,List<Double>> e:byEvent.entrySet()){List<Double> scores=e.getValue();if(scores.size()<3)continue;eligible++;scores.sort(Collections.reverseOrder());double score=.5*scores.get(0)+.3*scores.get(1)+.2*scores.get(2);if(score>first){second=first;first=score;best=e.getKey();}else second=Math.max(second,score);}
  // Provisional conservative thresholds; no auto-write until actual wedding-photo evaluation.
  return eligible==4&&first>=.65&&first-second>=.06?best:EventRules.UNKNOWN;
 }
 @Override public void close()throws OrtException{session.close();}
}
