package com.wedding.gallery;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.*;
import java.net.*;
import java.security.*;
import org.json.JSONObject;
final class AppUpdater {
 static final String ENDPOINT="https://wedding-gallery-ai-default-rtdb.firebaseio.com/settings/app.json";
 static final String CERT="f8772c75113590b8a3f548b73cce925a73dc417346674bca2976c7028e7621de";
 static final long LIMIT=300L*1024*1024;
 final Activity activity;
 AppUpdater(Activity a){activity=a;}
 void check(){ProgressDialog p=ProgressDialog.show(activity,"Software update","Checking Firebase…",true,false);new Thread(()->{try{JSONObject info;HttpURLConnection c=connect(ENDPOINT);try{if(c.getResponseCode()!=200)throw new IOException("Firebase returned HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>65536)throw new IOException("Version record is too large");out.write(b,0,n);}String data=out.toString("UTF-8");if(data.trim().equals("null"))throw new IOException("No version has been published");info=new JSONObject(data);}}finally{c.disconnect();}
 PackageInfo installed=activity.getPackageManager().getPackageInfo(activity.getPackageName(),0);long v=info.getLong("versionCode");if(!activity.getPackageName().equals(info.getString("applicationId"))||!info.optBoolean("permanentSigning")||!CERT.equalsIgnoreCase(info.getString("signingCertificateSha256")))throw new IOException("Not a permanently signed update for this app");
 if(v<=installed.getLongVersionCode()){activity.runOnUiThread(()->{p.dismiss();dialog("You're up to date","Installed version: "+installed.versionName);});return;}
 String url=info.getString("downloadUrl"),sha=info.getString("sha256"),name=info.getString("versionName");long size=info.getLong("sizeBytes");if(!sha.matches("[a-fA-F0-9]{64}")||size<=0||size>LIMIT||!"https".equalsIgnoreCase(new URL(url).getProtocol()))throw new IOException("Invalid APK metadata");
 activity.runOnUiThread(()->{p.dismiss();new AlertDialog.Builder(activity).setTitle("Update available").setMessage("Installed: "+installed.versionName+"\nAvailable: "+name+"\nSize: "+(size/1048576)+" MB").setPositiveButton("Download and install",(d,w)->download(url,sha,size,v)).setNegativeButton("Later",null).show();});
 }catch(Exception e){activity.runOnUiThread(()->{p.dismiss();dialog("Update check unavailable",e.getMessage());});}},"update-check").start();}
 void download(String url,String expected,long size,long version){if(!activity.getPackageManager().canRequestPackageInstalls()){new AlertDialog.Builder(activity).setTitle("Allow app updates").setMessage("Enable Allow from this source, then return to Check for updates. Android requires your approval.").setPositiveButton("Settings",(d,w)->activity.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName())))).setNegativeButton("Cancel",null).show();return;}
 ProgressDialog p=new ProgressDialog(activity);p.setTitle("Downloading update");p.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);p.setMax(100);p.setCancelable(false);p.show();new Thread(()->{File dir=new File(activity.getCacheDir(),"updates"),file=new File(dir,"update.apk");try{if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create update folder");MessageDigest md=MessageDigest.getInstance("SHA-256");long total=0;HttpURLConnection c=connect(url);try{if(c.getResponseCode()!=200)throw new IOException("APK host returned HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(file)){byte[] b=new byte[65536];int n,last=-1;while((n=in.read(b))!=-1){total+=n;if(total>size||total>LIMIT)throw new IOException("APK exceeds expected size");md.update(b,0,n);out.write(b,0,n);int percent=(int)(100*total/size);if(percent!=last){last=percent;activity.runOnUiThread(()->p.setProgress(percent));}}}}finally{c.disconnect();}
 if(total!=size||!hex(md.digest()).equalsIgnoreCase(expected))throw new IOException("APK checksum or size mismatch");PackageManager pm=activity.getPackageManager();PackageInfo apk=pm.getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);if(apk==null||!activity.getPackageName().equals(apk.packageName)||apk.getLongVersionCode()!=version||apk.signingInfo==null)throw new IOException("APK package or version mismatch");android.content.pm.Signature[] signers=apk.signingInfo.getApkContentsSigners();if(signers.length!=1||!CERT.equals(hex(MessageDigest.getInstance("SHA-256").digest(signers[0].toByteArray()))))throw new IOException("APK signing certificate mismatch");
 activity.runOnUiThread(()->{p.dismiss();try{Uri uri=FileProvider.getUriForFile(activity,activity.getPackageName()+".updates",file);Intent intent=new Intent(Intent.ACTION_VIEW);intent.setDataAndType(uri,"application/vnd.android.package-archive");intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);activity.startActivity(intent);}catch(Exception e){dialog("Installation unavailable",e.getMessage());}});
 }catch(Exception e){file.delete();activity.runOnUiThread(()->{p.dismiss();dialog("Download failed",e.getMessage());});}},"update-download").start();}
 static HttpURLConnection connect(String url)throws Exception{URL u=new URL(url);if(!"https".equalsIgnoreCase(u.getProtocol()))throw new IOException("HTTPS required");HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setConnectTimeout(20000);c.setReadTimeout(60000);c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept-Encoding","identity");return c;}
 static String hex(byte[] bytes){StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return s.toString();}
 void dialog(String title,String message){if(!activity.isFinishing())new AlertDialog.Builder(activity).setTitle(title).setMessage(message).setPositiveButton("OK",null).show();}
}