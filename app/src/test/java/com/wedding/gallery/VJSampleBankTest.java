package com.wedding.gallery;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class VJSampleBankTest {
 @Test public void keepsMinimumButAvoidsRepeatedNearDuplicates(){
  List<float[]> bank=new ArrayList<>();
  for(int i=0;i<200;i++)VJSampleBank.add(bank,new float[]{1,0},true);
  assertEquals(3,bank.size());assertTrue(VJSampleBank.add(bank,new float[]{0,1},true));assertEquals(4,bank.size());
 }
 @Test public void acceptsNovelSamplesAtCapacityWithoutGrowing(){
  List<float[]> bank=new ArrayList<>();for(int i=0;i<VJSampleBank.CAPACITY;i++)bank.add(new float[]{1,0});
  assertTrue(VJSampleBank.add(bank,new float[]{0,1},true));assertEquals(VJSampleBank.CAPACITY,bank.size());
  assertFalse(VJSampleBank.add(bank,new float[]{0,1},true));assertFalse(VJSampleBank.add(bank,new float[]{Float.NaN,1},true));assertFalse(VJSampleBank.add(bank,new float[]{1,0,0},true));
 }
}
