package com.wedding.gallery;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class GroupsTest {
 @Test public void matchesAndSeparates(){Groups g=new Groups();g.add(new float[]{1,0},"a",null);g.add(new float[]{.99f,.01f},"b",null);g.add(new float[]{0,1},"b",null);assertEquals(2,g.people.size());assertEquals(2,g.people.get(0).photos.size());assertEquals(Collections.singleton("b"),Groups.filter(g.people,true));assertEquals(2,Groups.filter(g.people,false).size());}
 @Test public void separateFacesInSamePhoto(){Groups g=new Groups();g.add(new float[]{1,0},"a",null);g.add(new float[]{1,0},"a",null);assertEquals(2,g.people.size());}
 @Test public void emptyAndZero(){assertTrue(Groups.filter(Collections.emptyList(),true).isEmpty());assertEquals(-1,Groups.cosine(new float[]{0},new float[]{1}),0);}
}
