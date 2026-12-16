package com.wedding.gallery;
import java.util.*;
final class EventRules {
 static final String UNKNOWN="Unclassified";
 static final String[] CATEGORIES={"Haldi","Muhurtam","Reception","Pre-wedding",UNKNOWN};
 static boolean valid(String category){return Arrays.asList(CATEGORIES).contains(category);}
 static double cue(Map<String,Float> labels,String... names){double best=0;for(String n:names)best=Math.max(best,labels.getOrDefault(n,0f));return best;}
 static String classify(Map<String,Float> l,double yellow){
  double people=cue(l,"person","bride","groom","interaction"),wedding=cue(l,"marriage","bride","groom"),floral=cue(l,"flower","petal","wreath","centrepiece"),traditional=cue(l,"sari","bangle","jewellery","jewelry","garland","headdress"),fire=cue(l,"fire","bonfire"),ritual=cue(l,"ceremony","tradition","garland","wreath","religion","temple"),formal=cue(l,"tuxedo","blazer","gown","suit","dress"),stage=cue(l,"ballroom","concert","curtain","neon","party","chandelier","stage","lighting"),nature=cue(l,"garden","park","beach","mountain","lake","river","forest","waterfall","field","sunset"),pose=cue(l,"model","love","interaction"),play=cue(l,"fun","laugh","smile","interaction");
  double[] scores=new double[4];
  if(yellow>=.16&&floral>=.48&&people>=.55&&play>=.40)scores[0]=.40*Math.min(1,yellow/.32)+.24*floral+.20*people+.16*play;
  if(traditional>=.48&&wedding>=.48&&Math.max(fire,ritual)>=.45)scores[1]=.34*traditional+.33*wedding+.33*Math.max(fire,ritual);
  if(formal>=.52&&stage>=.50&&people>=.50)scores[2]=.37*formal+.38*stage+.25*people;
  if(nature>=.60&&pose>=.48&&people>=.50&&stage<.55&&fire<.45)scores[3]=.40*nature+.35*pose+.25*people;
  int best=0;double second=0;for(int i=1;i<4;i++){if(scores[i]>scores[best]){second=scores[best];best=i;}else second=Math.max(second,scores[i]);}
  return scores[best]>=.57&&scores[best]-second>=.10?CATEGORIES[best]:UNKNOWN;
 }
}
