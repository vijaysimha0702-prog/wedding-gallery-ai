package com.wedding.gallery;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import androidx.documentfile.provider.DocumentFile;
import java.io.*;
import java.util.Locale;

final class OriginalDownloads {
 private final ContentResolver resolver;
 private final DocumentFile folder;
 OriginalDownloads(Context context,Uri tree){resolver=context.getContentResolver();folder=tree==null?null:DocumentFile.fromTreeUri(context,tree);}
 private String name(Uri source,String mime){
  String n=null;
  try(Cursor c=resolver.query(source,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())n=c.getString(0);}catch(Exception ignored){}
  if(n==null||n.trim().isEmpty()){String ext=android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);n="Wedding-"+java.util.UUID.randomUUID()+(ext==null?".img":"."+ext);}
  n=n.replaceAll("[\\\\/:*?<>|\\p{Cntrl}]","_").replace((char)34,'_').trim();
  if(n.isEmpty()||n.equals(".")||n.equals(".."))n="Wedding-"+java.util.UUID.randomUUID()+".img";
  return n;
 }
 void save(String reference)throws IOException{
  Uri source=Uri.parse(reference);String mime=resolver.getType(source);
  if(mime==null||!mime.startsWith("image/"))mime="application/octet-stream";
  String name=name(source,mime);Uri dest=null;DocumentFile created=null;boolean success=false;
  try(InputStream in=resolver.openInputStream(source)){
   if(in==null)throw new IOException("Original unavailable");
   if(folder!=null){
    if(!folder.isDirectory()||!folder.canWrite())throw new IOException("Destination unavailable");
    created=folder.createFile(mime,name);if(created==null)throw new IOException("Cannot create file");dest=created.getUri();
   }else if(Build.VERSION.SDK_INT>=29){
    ContentValues values=new ContentValues();values.put(MediaStore.MediaColumns.DISPLAY_NAME,name);values.put(MediaStore.MediaColumns.MIME_TYPE,mime);values.put(MediaStore.MediaColumns.RELATIVE_PATH,"Download/Wedding Gallery AI");values.put(MediaStore.MediaColumns.IS_PENDING,1);
    dest=resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);if(dest==null)throw new IOException("Cannot create download");
   }else throw new IOException("Choose a download folder");
   try(OutputStream out=resolver.openOutputStream(dest,"w")){
    if(out==null)throw new IOException("Cannot open destination");
    byte[] buffer=new byte[128*1024];int count;long written=0;while((count=in.read(buffer))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Download interrupted");out.write(buffer,0,count);written+=count;}
    if(written==0)throw new IOException("Original is empty");
   }
   if(folder==null&&Build.VERSION.SDK_INT>=29){ContentValues ready=new ContentValues();ready.put(MediaStore.MediaColumns.IS_PENDING,0);if(resolver.update(dest,ready,null,null)!=1)throw new IOException("Cannot publish download");}
   success=true;
  }finally{if(!success&&dest!=null){try{if(created!=null)created.delete();else resolver.delete(dest,null,null);}catch(Exception ignored){}}}
 }
}
