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

/** SCRFD-10G five-point detector and AdaFace IR-101, kept separate from SFace embeddings. */
final class FaceModelReview {
 static final String SCRFD_SOURCE="https://huggingface.co/globalnebula/insightface-buffalo-l-onnx/blob/main/scrfd_10g.onnx";
 static final String ADA_SOURCE="https://huggingface.co/yakhyo/uniface-weights/blob/main/adaface_ir_101.onnx";
 static final String SCRFD_HASH="5838f7fe053675b1c7a08b633df49e7af5495cee0493c7dcf6697200b85b5b91";
 static final String ADA_HASH="f2eb07d03de0af560a82e1214df799fec5e09375d43521e2868f9dc387e5a43e";
 static File file(Context c,boolean recognition){File d=new File(c.getFilesDir(),"optional-models");d.mkdirs();return new File(d,recognition?"adaface-ir101-"+ADA_HASH.substring(0,12)+".onnx":"scrfd-10g-"+SCRFD_HASH.substring(0,12)+".onnx");}
 static void install(Context c,Uri uri,boolean recognition)throws Exception{
  File dst=file(c,recognition),tmp=File.createTempFile("face-model-",".partial",dst.getParentFile());String expected=recognition?ADA_HASH:SCRFD_HASH;
  try{
   MessageDigest digest=MessageDigest.getInstance("SHA-256");try(InputStream in=c.getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(tmp)){if(in==null)throw new IOException("Cannot open model file");byte[] buf=new byte[65536];int n;long total=0;while((n=in.read(buf))!=-1){total+=n;if(total>(recognition?300L:30L)*1024*1024)throw new IOException("Unexpected model size");digest.update(buf,0,n);out.write(buf,0,n);}out.getFD().sync();}
   StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));if(!expected.equals(hex.toString()))throw new IOException("Checksum mismatch: select the exact compatible licensed model");
   Bitmap test=Bitmap.createBitmap(recognition?112:640,recognition?112:640,Bitmap.Config.ARGB_8888);
   try{test.eraseColor(Color.GRAY);if(recognition){try(Recognizer model=new Recognizer(tmp)){model.embed(test);}}else{try(Detector model=new Detector(tmp)){model.detect(test);}}}finally{test.recycle();}
   Files.move(tmp.toPath(),dst.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
  }finally{tmp.delete();}
 }
 static final class Face {final RectF box;final float[] landmarks;final float score;Face(RectF box,float[] landmarks,float score){this.box=box;this.landmarks=landmarks;this.score=score;}}
 static OrtSession session(OrtEnvironment env,File file)throws OrtException{try(OrtSession.SessionOptions options=new OrtSession.SessionOptions()){options.setIntraOpNumThreads(2);options.setInterOpNumThreads(1);return env.createSession(file.getAbsolutePath(),options);}}
 static float[][] matrix(Object value)throws IOException{
  if(value instanceof float[][])return (float[][])value;
  if(value instanceof float[][][]&&((float[][][])value).length==1)return ((float[][][])value)[0];
  throw new IOException("Unexpected face-model output rank");
 }
 static final class Detector implements AutoCloseable {
  final OrtEnvironment env=OrtEnvironment.getEnvironment();final OrtSession session;final String input;static final int SIZE=640;
  Detector(File file)throws Exception{session=session(env,file);if(session.getInputNames().size()!=1||session.getOutputNames().size()!=9){session.close();throw new IOException("Expected nine-output SCRFD-10G landmark graph");}input=session.getInputNames().iterator().next();}
  List<Face> detect(Bitmap bitmap)throws Exception{
   float scale=Math.min((float)SIZE/bitmap.getWidth(),(float)SIZE/bitmap.getHeight());int w=Math.max(1,(int)(bitmap.getWidth()*scale)),h=Math.max(1,(int)(bitmap.getHeight()*scale));Bitmap resized=Bitmap.createScaledBitmap(bitmap,w,h,true);
   int n=SIZE*SIZE;float[] data=new float[n*3];Arrays.fill(data,-127.5f/128);
   try{int[] pixels=new int[w*h];resized.getPixels(pixels,0,w,0,0,w,h);for(int y=0;y<h;y++)for(int x=0;x<w;x++){int p=pixels[y*w+x],i=y*SIZE+x;data[i]=(Color.red(p)-127.5f)/128;data[n+i]=(Color.green(p)-127.5f)/128;data[2*n+i]=(Color.blue(p)-127.5f)/128;}}finally{if(resized!=bitmap)resized.recycle();}
   ArrayList<Face> candidates=new ArrayList<>();
   try(OnnxTensor t=OnnxTensor.createTensor(env,FloatBuffer.wrap(data),new long[]{1,3,SIZE,SIZE});OrtSession.Result result=session.run(Collections.singletonMap(input,t))){
    Map<String,float[][]> outputs=new HashMap<>();
    for(int i=0;i<result.size();i++){float[][] rows=matrix(result.get(i).getValue());if(rows.length==0||rows[0].length==0)throw new IOException("Empty SCRFD output");outputs.put(rows.length+":"+rows[0].length,rows);}
    for(int stride:new int[]{8,16,32}){
     int grid=SIZE/stride,count=grid*grid*2;float[][] score=outputs.get(count+":1"),box=outputs.get(count+":4"),landmark=outputs.get(count+":10");if(score==null||box==null||landmark==null)throw new IOException("SCRFD tensor layout mismatch at stride "+stride);
     for(int i=0;i<count;i++){float probability=score[i][0];if(!Float.isFinite(probability)||probability<.60f)continue;
      float cx=((i/2)%grid)*stride,cy=((i/2)/grid)*stride;
      float l=(cx-box[i][0]*stride)/scale,t0=(cy-box[i][1]*stride)/scale,r=(cx+box[i][2]*stride)/scale,b=(cy+box[i][3]*stride)/scale;
      if(!Float.isFinite(l+t0+r+b))continue;
      RectF rect=new RectF(Math.max(0,l),Math.max(0,t0),Math.min(bitmap.getWidth(),r),Math.min(bitmap.getHeight(),b));if(rect.width()<24||rect.height()<24)continue;
      float[] points=new float[10];boolean valid=true;for(int j=0;j<5;j++){points[2*j]=(cx+landmark[i][2*j]*stride)/scale;points[2*j+1]=(cy+landmark[i][2*j+1]*stride)/scale;if(!Float.isFinite(points[2*j]+points[2*j+1]))valid=false;}
      if(valid)candidates.add(new Face(rect,points,probability));
     }
    }
   }
   candidates.sort((a,b)->Float.compare(b.score,a.score));ArrayList<Face> kept=new ArrayList<>();for(Face f:candidates){boolean overlap=false;for(Face old:kept)if(YoloPerson.iou(f.box,old.box)>.4){overlap=true;break;}if(!overlap){kept.add(f);if(kept.size()>=200)break;}}return kept;
  }
  @Override public void close()throws OrtException{session.close();}
 }
 // Five-point similarity transform into the standard ArcFace/AdaFace 112px coordinate template.
 static Bitmap align(Bitmap photo,Face face)throws IOException{
  float[] dst={38.2946f,51.6963f,73.5318f,51.5014f,56.0252f,71.7366f,41.5493f,92.3655f,70.7299f,92.2041f};float[] src=face.landmarks;
  double sx=0,sy=0,dx=0,dy=0;for(int i=0;i<5;i++){sx+=src[2*i];sy+=src[2*i+1];dx+=dst[2*i];dy+=dst[2*i+1];}sx/=5;sy/=5;dx/=5;dy/=5;
  double a=0,b=0,den=0;for(int i=0;i<5;i++){double x=src[2*i]-sx,y=src[2*i+1]-sy,u=dst[2*i]-dx,v=dst[2*i+1]-dy;a+=x*u+y*v;b+=x*v-y*u;den+=x*x+y*y;}
  if(den<1e-6)throw new IOException("Degenerate face landmarks");a/=den;b/=den;
  if(!Double.isFinite(a+b)||Math.hypot(a,b)<.05||Math.hypot(a,b)>10)throw new IOException("Unusable face alignment");
  Matrix transform=new Matrix();transform.setValues(new float[]{(float)a,(float)-b,(float)(dx-a*sx+b*sy),(float)b,(float)a,(float)(dy-b*sx-a*sy),0,0,1});
  Bitmap aligned=Bitmap.createBitmap(112,112,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(aligned);canvas.drawColor(Color.BLACK);canvas.drawBitmap(photo,transform,new Paint(Paint.FILTER_BITMAP_FLAG));return aligned;
 }
 static final class Recognizer implements AutoCloseable {
  final OrtEnvironment env=OrtEnvironment.getEnvironment();final OrtSession session;final String input;
  Recognizer(File file)throws Exception{session=session(env,file);if(session.getInputNames().size()!=1){session.close();throw new IOException("Unexpected AdaFace input");}input=session.getInputNames().iterator().next();}
  float[] embed(Bitmap aligned)throws Exception{
   if(aligned.getWidth()!=112||aligned.getHeight()!=112)throw new IOException("AdaFace requires 112px aligned face");
   int n=112*112;int[] pixels=new int[n];aligned.getPixels(pixels,0,112,0,0,112,112);float[] data=new float[n*3];for(int i=0;i<n;i++){int p=pixels[i];data[i]=(Color.blue(p)-127.5f)/127.5f;data[n+i]=(Color.green(p)-127.5f)/127.5f;data[2*n+i]=(Color.red(p)-127.5f)/127.5f;}
   try(OnnxTensor t=OnnxTensor.createTensor(env,FloatBuffer.wrap(data),new long[]{1,3,112,112});OrtSession.Result result=session.run(Collections.singletonMap(input,t))){
    float[] v=null;for(int i=0;i<result.size();i++){Object value=result.get(i).getValue();if(value instanceof float[][]&&((float[][])value).length==1&&((float[][])value)[0].length==512){v=((float[][])value)[0].clone();break;}if(value instanceof float[]&&((float[])value).length==512){v=((float[])value).clone();break;}}
    if(v==null)throw new IOException("AdaFace 512-dimensional embedding missing");double norm=0;for(float x:v){if(!Float.isFinite(x))throw new IOException("Invalid AdaFace embedding");norm+=x*x;}if(norm<1e-10)throw new IOException("Empty AdaFace embedding");for(int i=0;i<v.length;i++)v[i]/=(float)Math.sqrt(norm);return v;
   }
  }
  float[] embed(Bitmap photo,Face face)throws Exception{Bitmap aligned=align(photo,face);try{return embed(aligned);}finally{aligned.recycle();}}
  @Override public void close()throws OrtException{session.close();}
 }
 static double cosine(float[] a,float[] b){if(a.length!=b.length)return -1;double dot=0;for(int i=0;i<a.length;i++)dot+=a[i]*b[i];return dot;}
}
