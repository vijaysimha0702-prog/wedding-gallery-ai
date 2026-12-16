package com.wedding.gallery;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class EventTrainingTest {
 private float[] signature(int bin){float[] f=new float[EventTraining.DIM];for(int region=0;region<3;region++){f[region*30+bin]=.8f;f[region*30+29]=.2f;}return f;}
 private List<float[]> examples(int bin){return Arrays.asList(signature(bin),signature(bin),signature(bin));}
 @Test public void learnsTwoDistinctOutfits(){EventTraining model=new EventTraining();model.references.put("Haldi",examples(6));model.references.put("Reception",examples(3));assertTrue(model.ready());assertEquals("Haldi",model.predict(signature(6)));assertEquals("Reception",model.predict(signature(3)));assertEquals("Unclassified",model.predict(signature(12)));}
 @Test public void avoidsOverlappingOutfits(){EventTraining model=new EventTraining();model.references.put("Haldi",examples(6));model.references.put("Muhurtam",examples(6));assertEquals("Unclassified",model.predict(signature(6)));}
 @Test public void requiresMultipleTrainedCategories(){EventTraining model=new EventTraining();model.references.put("Haldi",examples(6));assertFalse(model.ready());assertEquals("Unclassified",model.predict(signature(6)));}
 @Test public void neuralReferencesSeparateSceneCategories(){EventTraining m=new EventTraining();float[] a={1,0,0},b={0,1,0};m.visualReferences.put("Haldi",Arrays.asList(a,a,a));m.visualReferences.put("Reception",Arrays.asList(b,b,b));assertTrue(m.visualReady());assertEquals("Haldi",m.predictVisual(a));assertEquals("Reception",m.predictVisual(b));assertEquals("Unclassified",m.predictVisual(new float[]{1,1,0}));}
 @Test public void legacyColorTrainingDoesNotCountAsNeuralTraining(){EventTraining m=new EventTraining();m.references.put("Haldi",examples(6));m.references.put("Reception",examples(3));assertFalse(m.visualReady());}
}
