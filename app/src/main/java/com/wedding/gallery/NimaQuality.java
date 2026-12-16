package com.wedding.gallery;
import android.content.Context;
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.Color;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.DataType;
import java.io.*;
import java.nio.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.*;

/** NIMA aesthetic and technical MobileNet models, rated distributions from 1 to 10. */
final class NimaQuality implements AutoCloseable {
 static final String SOURCE="https://huggingface.co/litert-community/NIMA-LiteRT";
 static final String AESTHETIC="a5051a0fcced735682735e3e0fd58ee54c83ed664282a003f52235b3dbcb9320";
 static final String TECHNICAL="34fe245d9b6ae14f48cc1b0e276b93d18b905083dafe24f502e862dd8b81f0fa";
 private final Interpreter interpreter;
 static File file(Context c,boolean technical){File d=new File(c.getFilesDir(),"optional-models");d.mkdirs();return new File(d,"nima-"+(technical?"technical-"+TECHNICAL.substring(0,12):"aesthetic-"+AESTHETIC.substring(0,12))+".tflite");}
 NimaQuality(File file)throws IOException{
  interpreter=new Interpreter(file,new Interpreter.Options().setNumThreads(2));
  int[] out=interpreter.getOutputTensor(0).shape();
  if(!Arrays.equals(interpreter.getInputTensor(0).shape(),new int[]{1,224,224,3})||!(Arrays.equals(out,new int[]{1,10})||Arrays.equals(out,new int[]{10}))||interpreter.getInputTensor(0).dataType()!=DataType.FLOAT32||interpreter.getOutputTensor(0).dataType()!=DataType.FLOAT32){interpreter.close();throw new IOException("Unexpected NIMA tensor shape or type");}
 }
 static void install(Context c,Uri uri)throws Exception{
  File dst=file(c,false),tmp=File.createTempFile("nima-",".partial",dst.getParentFile());
  try{
   MessageDigest digest=MessageDigest.getInstance("SHA-256");try(InputStream in=c.getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(tmp)){if(in==null)throw new IOException("Cannot open file");byte[] buf=new byte[65536];int n;long total=0;while((n=in.read(buf))!=-1){total+=n;if(total>12*1024*1024)throw new IOException("Unexpected NIMA file size");digest.update(buf,0,n);out.write(buf,0,n);}out.getFD().sync();}
   StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));String hash=hex.toString();if(!AESTHETIC.equals(hash)&&!TECHNICAL.equals(hash))throw new IOException("Checksum mismatch: choose the supported NIMA aesthetic or technical file");
   dst=file(c,TECHNICAL.equals(hash));
   try(NimaQuality model=new NimaQuality(tmp)){Bitmap sample=Bitmap.createBitmap(224,224,Bitmap.Config.ARGB_8888);try{sample.eraseColor(Color.GRAY);model.score(sample);}finally{sample.recycle();}}
   Files.move(tmp.toPath(),dst.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
  }finally{tmp.delete();}
 }
 double score(Bitmap b)throws IOException{
  Bitmap small=Bitmap.createScaledBitmap(b,224,224,true);ByteBuffer input=ByteBuffer.allocateDirect(224*224*3*4).order(ByteOrder.nativeOrder());
  try{int[] pixels=new int[224*224];small.getPixels(pixels,0,224,0,0,224,224);for(int p:pixels){input.putFloat(Color.red(p)/127.5f-1f);input.putFloat(Color.green(p)/127.5f-1f);input.putFloat(Color.blue(p)/127.5f-1f);}}finally{if(small!=b)small.recycle();}
  input.rewind();ByteBuffer output=ByteBuffer.allocateDirect(40).order(ByteOrder.nativeOrder());interpreter.run(input,output);output.rewind();
  double sum=0,weighted=0;for(int i=1;i<=10;i++){float probability=output.getFloat();if(!Float.isFinite(probability)||probability<0||probability>1.001f)throw new IOException("Invalid NIMA probability distribution");sum+=probability;weighted+=i*probability;}
  if(Math.abs(sum-1)>.02)throw new IOException("NIMA probabilities do not sum to 1");return weighted/sum;
 }
 @Override public void close(){interpreter.close();}
}
