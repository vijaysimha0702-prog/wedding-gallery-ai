package com.wedding.gallery;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class VJModelTest {
 private Map<String,List<float[]>> data(){
  Map<String,List<float[]>> m=new LinkedHashMap<>();
  String[] labels={"Haldi","Muhurtam","Reception","Pre-wedding"};
  for(int i=0;i<4;i++){float[] a=new float[5];a[i]=1;float[] b=a.clone();b[4]=.1f;float[] c=a.clone();c[4]=-.1f;m.put(labels[i],Arrays.asList(a,b,c));}return m;
 }
 @Test public void learnsAllEventsAndRejectsNovelOrAmbiguous(){
  VJModel m=VJModel.train(data());assertEquals(4,m.categoryCount());assertEquals("Haldi",m.predict(new float[]{1,.05f,0,0,0}));assertEquals("Reception",m.predict(new float[]{0,0,1,0,0}));assertEquals(EventRules.UNKNOWN,m.predict(new float[]{1,1,0,0,0}));assertEquals(EventRules.UNKNOWN,m.predict(new float[]{0,0,0,0,1}));assertEquals(EventRules.UNKNOWN,m.predict(new float[]{Float.NaN,0,0,0,0}));
 }
 @Test public void insufficientOrIncompatibleData(){Map<String,List<float[]>> d=data();d.remove("Haldi");d.remove("Muhurtam");d.remove("Reception");VJModel m=VJModel.train(d);assertEquals(EventRules.UNKNOWN,m.predict(new float[]{0,0,0,1,0}));assertEquals(EventRules.UNKNOWN,m.predict(new float[]{1}));}
 @Test public void conservativeFusion(){String u=EventRules.UNKNOWN;assertEquals("Haldi",VJModel.combine("Haldi",u,u,4));assertEquals(u,VJModel.combine("Haldi","Reception","Haldi",4));assertEquals(u,VJModel.combine("Haldi",u,u,2));assertEquals("Haldi",VJModel.combine("Haldi",u,"Haldi",2));assertEquals(u,VJModel.combine(u,u,"Haldi",4));}
}
