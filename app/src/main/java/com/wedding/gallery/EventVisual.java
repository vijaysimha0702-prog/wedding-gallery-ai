package com.wedding.gallery;
import android.content.Context;
import android.graphics.Bitmap;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.imageembedder.ImageEmbedder;
final class EventVisual implements AutoCloseable {
 private final ImageEmbedder embedder;
 EventVisual(Context context){
  embedder=ImageEmbedder.createFromOptions(context,ImageEmbedder.ImageEmbedderOptions.builder()
   .setBaseOptions(BaseOptions.builder().setModelAssetPath("event-embedder-v1.tflite").build())
   .setRunningMode(RunningMode.IMAGE).setL2Normalize(true).setQuantize(false).build());
 }
 private float[] vector(Bitmap b){
  Bitmap safe=b.getConfig()==Bitmap.Config.ARGB_8888?b:b.copy(Bitmap.Config.ARGB_8888,false);
  MPImage image=new BitmapImageBuilder(safe).build();
  try{return embedder.embed(image).embeddingResult().embeddings().get(0).floatEmbedding().clone();}
  finally{image.close();if(safe!=b)safe.recycle();}
 }
 float[] features(Bitmap b){
  float[] scene=vector(b);
  int w=b.getWidth(),h=b.getHeight(),x=w/8,y=h/4;
  Bitmap crop=Bitmap.createBitmap(b,x,y,Math.max(1,w-2*x),Math.max(1,h-y));
  try{
   float[] outfit=vector(crop),result=new float[scene.length+outfit.length];
   for(int i=0;i<scene.length;i++)result[i]=scene[i]*(float)Math.sqrt(.55);
   for(int i=0;i<outfit.length;i++)result[scene.length+i]=outfit[i]*(float)Math.sqrt(.45);
   return result;
  }finally{if(crop!=b)crop.recycle();}
 }
 public void close(){embedder.close();}
}
