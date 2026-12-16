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
}
