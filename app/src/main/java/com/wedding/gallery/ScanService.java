package com.wedding.gallery;
import android.app.*;
import android.content.*;
import android.os.*;
public class ScanService extends Service {
 static final String CHANNEL="photo_scanning"; static final int ID=7001;
 static volatile ScanService active;
 PowerManager.WakeLock lock;volatile int lastDone=0,lastTotal=0;
 @Override public void onCreate(){super.onCreate();active=this;if(Build.VERSION.SDK_INT>=26){getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"Photo processing",NotificationManager.IMPORTANCE_LOW));}PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);lock=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"WeddingGallery:scan");lock.setReferenceCounted(false);lock.acquire(6*60*60*1000L);}
 Notification notification(String text,int done,int total,boolean ongoing){Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);b.setSmallIcon(android.R.drawable.ic_menu_gallery).setContentTitle("Wedding Gallery AI").setContentText(text).setContentIntent(pi).setOngoing(ongoing).setOnlyAlertOnce(true);if(ongoing)b.setProgress(total,done,total==0);return b.build();}
 @Override public int onStartCommand(Intent intent,int flags,int id){startForeground(ID,notification("Preparing photos",0,0,true));return START_NOT_STICKY;}
 static void progress(String text,int done,int total){ScanService s=active;if(s!=null){s.lastDone=done;s.lastTotal=total;s.getSystemService(NotificationManager.class).notify(ID,s.notification(text,done,total,true));}}
 static void refresh(String message){ScanService s=active;if(s!=null)progress(message,s.lastDone,s.lastTotal);}
 static void finish(String text){ScanService s=active;if(s!=null){s.stopForeground(true);s.getSystemService(NotificationManager.class).notify(ID+1,s.notification(text,0,0,false));s.stopSelf();}}
 @Override public void onDestroy(){if(lock!=null&&lock.isHeld())lock.release();active=null;super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
