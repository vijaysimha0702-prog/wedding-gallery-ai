package com.wedding.gallery;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class EventRulesTest {
 private Map<String,Float> labels(String... names){Map<String,Float> map=new HashMap<>();for(String name:names)map.put(name,.9f);return map;}
 @Test public void haldiNeedsMultipleCues(){assertEquals("Haldi",EventRules.classify(labels("flower","person","smile"),.35));assertEquals("Unclassified",EventRules.classify(labels("person"),.75));}
 @Test public void ritualWedding(){assertEquals("Muhurtam",EventRules.classify(labels("sari","marriage","fire"),.04));}
 @Test public void stageReception(){assertEquals("Reception",EventRules.classify(labels("gown","party","person"),.05));}
 @Test public void scenicPortrait(){assertEquals("Pre-wedding",EventRules.classify(labels("garden","model","person"),.03));}
 @Test public void noForcedClassification(){assertEquals("Unclassified",EventRules.classify(labels("person","marriage"),.1));}
 @Test public void ambiguousCeremony(){assertEquals("Unclassified",EventRules.classify(labels("sari","marriage","fire","gown","party","person"),.02));}
 @Test public void muhurthamWithoutVisibleFire(){assertEquals("Muhurtam",EventRules.classify(labels("sari","marriage","ceremony"),.04));}
}
