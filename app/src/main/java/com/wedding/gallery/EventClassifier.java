package com.wedding.gallery;
import android.graphics.Bitmap;
import android.graphics.Color;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.label.*;
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions;
import java.util.*;
import java.util.concurrent.TimeUnit;
final class EventClassifier implements AutoCloseable {
 private final ImageLabeler labeler=ImageLabeling.getClient(new ImageLabelerOptions.Builder().setConfidenceThreshold(.35f).build());
 String classify(Bitmap b)throws Exception{
  Map<String,Float> labels=new HashMap<>();
  for(ImageLabel l:Tasks.await(labeler.process(InputImage.fromBitmap(b,0)),45,TimeUnit.SECONDS))labels.put(l.getText().toLowerCase(Locale.ROOT),l.getConfidence());
  int step=Math.max(1,Math.min(b.getWidth(),b.getHeight())/48),total=0,yellow=0;float[] hsv=new float[3];
  for(int y=0;y<b.getHeight();y+=step)for(int x=0;x<b.getWidth();x+=step){Color.colorToHSV(b.getPixel(x,y),hsv);total++;if(hsv[0]>=38&&hsv[0]<=72&&hsv[1]>=.45&&hsv[2]>=.55)yellow++;}
  return EventScene.match(b,EventRules.classify(labels,yellow/(double)Math.max(1,total)));
 }
 @Override public void close(){labeler.close();}
}
