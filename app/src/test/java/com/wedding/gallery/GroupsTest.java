package com.wedding.gallery;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class GroupsTest {
 @Test public void matchesAndSeparates(){Groups g=new Groups();g.add(new float[]{1,0},"a",null);g.add(new float[]{.99f,.01f},"b",null);g.add(new float[]{0,1},"b",null);assertEquals(2,g.people.size());assertEquals(2,g.people.get(0).photos.size());assertEquals(Collections.singleton("b"),Groups.filter(g.people,true));assertEquals(2,Groups.filter(g.people,false).size());}
 @Test public void separateFacesInSamePhoto(){Groups g=new Groups();g.add(new float[]{1,0},"a",null);g.add(new float[]{1,0},"a",null);assertEquals(2,g.people.size());}
 @Test public void emptyAndZero(){assertTrue(Groups.filter(Collections.emptyList(),true).isEmpty());assertEquals(-1,Groups.cosine(new float[]{0},new float[]{1}),0);}
 @Test public void ambiguousMatchCreatesSeparateGroup(){Groups g=new Groups();g.add(new float[]{1,0}, "a",null);g.add(new float[]{0,1},"a",null);g.add(new float[]{.707f,.707f},"b",null);assertEquals(3,g.people.size());}
 @Test public void learnsReferenceAndUsesIt(){Groups g=new Groups();Groups.Person p=g.add(new float[]{1,0},"a",null);assertSame(p,g.add(new float[]{.8f,.6f},"b",null));assertEquals(1,p.samples.size());assertSame(p,g.add(new float[]{.3f,.954f},"c",null));assertEquals(3,p.photos.size());}
 @Test public void mergeRetainsReferences(){Groups g=new Groups();Groups.Person p=g.add(new float[]{1,0},"a",null);Groups.Person q=g.add(new float[]{.8f,.6f},"a",null);g.merge(p,q);assertEquals(1,g.people.size());assertEquals(1,p.samples.size());}
 @Test(expected=IllegalArgumentException.class) public void rejectsInvalidVector(){new Groups().add(new float[]{0,0},"a",null);}
 @Test public void duplicateClustersDoNotRepeatCollections(){Groups.Person a=new Groups.Person("Bride",new float[]{1,0});Groups.Person b=new Groups.Person("Person 2",new float[]{1,.01f});Groups.Person c=new Groups.Person("Person 3",new float[]{1,.02f});a.photos.add("a");b.photos.add("b");c.photos.add("c");List<Groups.Candidate> result=Groups.candidates(Arrays.asList(b,c,a),true);assertEquals(1,result.size());assertEquals(3,result.get(0).members.size());assertSame(a,result.get(0).target());}
 @Test public void conflictingNamesAndManualRemovalsStaySeparate(){Groups.Person a=new Groups.Person("Bride",new float[]{1,0});Groups.Person b=new Groups.Person("Another",new float[]{1,0});a.photos.add("a");b.photos.add("b");assertTrue(Groups.candidates(Arrays.asList(a,b),true).isEmpty());b.name="Person 2";a.removedPhotos.add("b");assertTrue(Groups.candidates(Arrays.asList(a,b),true).isEmpty());a.removedPhotos.clear();a.photos.add("b");assertTrue(Groups.candidates(Arrays.asList(a,b),true).isEmpty());}
 @Test public void noTransitiveChainMerges(){Groups.Person a=new Groups.Person("Person 1",new float[]{1,0});Groups.Person b=new Groups.Person("Person 2",new float[]{.92f,.392f});Groups.Person c=new Groups.Person("Person 3",new float[]{.69f,.724f});a.photos.add("a");b.photos.add("b");c.photos.add("c");List<Groups.Candidate> result=Groups.candidates(Arrays.asList(a,b,c),true);assertEquals(1,result.size());assertEquals(2,result.get(0).members.size());}
}
