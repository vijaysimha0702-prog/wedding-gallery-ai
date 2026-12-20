package com.wedding.gallery;
import java.util.*;

/** Groups every detected face together at once (average linkage), instead of one face at a time.
 * Two faces from the same photo are never put in the same group. Pure Java, no Android classes. */
final class FaceRegroup {
 /** Minimum average cosine similarity between two groups before they are joined. */
 static final double STRICT=0.40,BALANCED=0.33,LOOSE=0.27;
 static final class Face {
  final String uri;final float[] vector;final String thumb;
  Face(String uri,float[] vector,String thumb){this.uri=uri;this.vector=vector;this.thumb=thumb;}
 }
 private static float[] unit(float[] v){
  if(v==null||v.length==0)return null;
  double s=0;for(float x:v){if(!Float.isFinite(x))return null;s+=(double)x*x;}
  if(s<1e-12)return null;
  float[] u=new float[v.length];double k=1/Math.sqrt(s);for(int i=0;i<v.length;i++)u[i]=(float)(v[i]*k);return u;
 }
 /** Average-linkage clustering. For unit vectors the average cosine between two groups is
  * dot(sumA,sumB)/(sizeA*sizeB), so only one sum vector per group is kept. */
 private static final class Clusterer {
  final int n,d;final double threshold;
  final double[][] sum;final int[] size,nn;final double[] nnSim;final boolean[] live;
  final List<Set<Integer>> photos=new ArrayList<>();final List<List<Integer>> members=new ArrayList<>();
  Clusterer(float[][] u,int[] photo,double threshold){
   n=u.length;d=n==0?0:u[0].length;this.threshold=threshold;
   sum=new double[n][d];size=new int[n];nn=new int[n];nnSim=new double[n];live=new boolean[n];
   for(int i=0;i<n;i++){
    for(int j=0;j<d;j++)sum[i][j]=u[i][j];
    size[i]=1;live[i]=true;nn[i]=-1;nnSim[i]=-1;
    Set<Integer> p=new HashSet<>();p.add(photo[i]);photos.add(p);
    List<Integer> m=new ArrayList<>();m.add(i);members.add(m);
   }
  }
  boolean conflict(int a,int b){
   Set<Integer> x=photos.get(a),y=photos.get(b);
   if(x.size()>y.size()){Set<Integer> t=x;x=y;y=t;}
   for(int p:x)if(y.contains(p))return true;
   return false;
  }
  /** Finds the most similar other group at or above the threshold that shares no photo with a. */
  void rescan(int a){
   double best=-1;int arg=-1;double[] sa=sum[a];
   for(int b=0;b<n;b++){
    if(b==a||!live[b])continue;
    double[] sb=sum[b];double dot=0;for(int j=0;j<d;j++)dot+=sa[j]*sb[j];
    double s=dot/((double)size[a]*size[b]);
    if(s<threshold||(arg>=0&&s<=best))continue;
    if(conflict(a,b))continue;
    best=s;arg=b;
   }
   nn[a]=arg;nnSim[a]=arg<0?-1:best;
  }
  List<List<Integer>> run(){
   for(int i=0;i<n;i++)rescan(i);
   while(true){
    int a=-1;double top=-1;
    for(int i=0;i<n;i++)if(live[i]&&nn[i]>=0&&nnSim[i]>top){top=nnSim[i];a=i;}
    if(a<0)break;
    int b=nn[a];
    if(b<0||!live[b]||conflict(a,b)){rescan(a);continue;}
    for(int j=0;j<d;j++)sum[a][j]+=sum[b][j];
    size[a]+=size[b];photos.get(a).addAll(photos.get(b));members.get(a).addAll(members.get(b));
    live[b]=false;nn[b]=-1;nnSim[b]=-1;
    rescan(a);
    // Average linkage never raises a similarity, so only groups whose best match was a or b need a new search.
    for(int x=0;x<n;x++)if(live[x]&&x!=a&&(nn[x]==a||nn[x]==b))rescan(x);
   }
   List<List<Integer>> out=new ArrayList<>();
   for(int i=0;i<n;i++)if(live[i])out.add(members.get(i));
   return out;
  }
 }
 /** Returns groups of face positions. All vectors must have the same length. */
 static List<List<Integer>> cluster(float[][] units,int[] photo,double threshold){
  return new Clusterer(units,photo,threshold).run();
 }
 /** Builds the new people list. Named people from before keep their name, cover photo,
  * manual photos and exclusions. Photos that produced no face now stay where they were. */
 static List<Groups.Person> build(List<Face> faces,double threshold,List<Groups.Person> previous,Collection<String> unreadable){
  List<Face> use=new ArrayList<>();List<float[]> units=new ArrayList<>();int dim=0;
  for(Face f:faces){float[] u=unit(f.vector);if(u==null)continue;if(dim==0)dim=u.length;if(u.length!=dim)continue;use.add(f);units.add(u);}
  Map<String,Integer> ids=new HashMap<>();int[] photo=new int[use.size()];
  for(int i=0;i<use.size();i++){Integer id=ids.get(use.get(i).uri);if(id==null){id=ids.size();ids.put(use.get(i).uri,id);}photo[i]=id;}
  List<List<Integer>> clusters=cluster(units.toArray(new float[0][]),photo,threshold);
  List<Groups.Person> out=new ArrayList<>();
  for(List<Integer> members:clusters){
   double[] centre=new double[dim];for(int i:members)for(int j=0;j<dim;j++)centre[j]+=units.get(i)[j];
   final double[] score=new double[units.size()];
   for(int i:members){double dot=0;for(int j=0;j<dim;j++)dot+=centre[j]*units.get(i)[j];score[i]=dot;}
   List<Integer> order=new ArrayList<>(members);
   order.sort((x,y)->Double.compare(score[y],score[x]));
   Face anchor=use.get(order.get(0));
   Groups.Person p=new Groups.Person("Person",anchor.vector.clone());
   int step=Math.max(1,order.size()/Groups.MAX_SAMPLES);
   for(int k=1;k<order.size()&&p.samples.size()<Groups.MAX_SAMPLES;k+=step)p.remember(use.get(order.get(k)).vector);
   for(int i:members)p.photos.add(use.get(i).uri);
   for(int i:order){if(use.get(i).thumb!=null){p.thumbnail=use.get(i).thumb;break;}}
   out.add(p);
  }
  out.sort((a,b)->Integer.compare(b.photos.size(),a.photos.size()));
  for(int i=0;i<out.size();i++)out.get(i).name="Person "+(i+1);
  Map<String,List<Integer>> where=new HashMap<>();
  for(int i=0;i<out.size();i++)for(String u:out.get(i).photos){List<Integer> l=where.get(u);if(l==null){l=new ArrayList<>();where.put(u,l);}l.add(i);}
  boolean[] claimed=new boolean[out.size()];
  List<Groups.Person> old=new ArrayList<>(previous);
  old.sort((a,b)->Integer.compare(b.photos.size(),a.photos.size()));
  List<Groups.Person> keep=new ArrayList<>();
  for(Groups.Person p:old){
   int[] counts=new int[out.size()];int readable=0;
   for(String u:p.photos){List<Integer> l=where.get(u);if(l==null)continue;readable++;for(int i:l)counts[i]++;}
   int best=-1;for(int i=0;i<counts.length;i++)if(counts[i]>0&&(best<0||counts[i]>counts[best]))best=i;
   boolean matched=best>=0&&counts[best]*2>=readable;
   if(Groups.named(p)){
    if(!matched||claimed[best]){keep.add(p);continue;}
    claimed[best]=true;Groups.Person q=out.get(best);
    q.name=p.name;if(p.thumbnail!=null)q.thumbnail=p.thumbnail;
    q.photos.addAll(p.photos);
   }else if(matched){
    Groups.Person q=out.get(best);
    for(String u:p.photos)if(!where.containsKey(u))q.photos.add(u);
   }else continue;
   Groups.Person q=out.get(best);
   q.removedPhotos.addAll(p.removedPhotos);q.photos.removeAll(q.removedPhotos);
  }
  out.addAll(keep);
  return out;
 }
}
