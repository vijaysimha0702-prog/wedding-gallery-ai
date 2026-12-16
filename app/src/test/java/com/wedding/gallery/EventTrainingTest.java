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
}
