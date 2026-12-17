package com.wedding.gallery;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class VJTargetMatchTest {
 private float[] color(int bin){float[] f=new float[90];for(int i=0;i<3;i++){f[i*30+bin]=.8f;f[i*30+29]=.2f;}return f;}
 @Test public void singleEventMatchesUnseenPhoto(){
  List<float[]> v=Arrays.asList(new float[]{1,0},new float[]{.99f,.05f});
  List<float[]> c=Collections.singletonList(color(6));
  assertEquals(VJTargetMatch.STRONG,VJTargetMatch.evaluate("Reception",new float[]{.99f,.1f},color(6),v,c,Collections.emptyMap(),Collections.emptyMap()));
  assertEquals(VJTargetMatch.REVIEW,VJTargetMatch.evaluate("Reception",null,color(6),v,c,Collections.emptyMap(),Collections.emptyMap()));
  assertEquals(VJTargetMatch.NONE,VJTargetMatch.evaluate("Reception",new float[]{0,1},color(3),v,c,Collections.emptyMap(),Collections.emptyMap()));
 }
 @Test public void otherEventCanVeto(){
  Map<String,List<float[]>> others=new HashMap<>();others.put("Haldi",Collections.singletonList(new float[]{.8f,.6f}));
  assertEquals(VJTargetMatch.NONE,VJTargetMatch.evaluate("Reception",new float[]{.8f,.6f},color(6),Collections.singletonList(new float[]{1,0}),Collections.singletonList(color(6)),others,Collections.emptyMap()));
 }
}
