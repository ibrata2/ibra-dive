package io.github.ibrata2.dive;
import android.content.*;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.util.DisplayMetrics;
import android.view.*;
import java.nio.ByteBuffer;

/** Pictures of the screen on Android 5 to 10, which the owner allows for each call. */
final class Capture {
 private static ImageReader reader;private static VirtualDisplay display;private static MediaProjection share;private static Bitmap last;
 static synchronized boolean start(Context c,int code,Intent data){
  stop();
  try{
   share=((MediaProjectionManager)c.getSystemService(Context.MEDIA_PROJECTION_SERVICE)).getMediaProjection(code,data);
   DisplayMetrics m=new DisplayMetrics();((WindowManager)c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(m);
   reader=ImageReader.newInstance(m.widthPixels,m.heightPixels,PixelFormat.RGBA_8888,2);
   display=share.createVirtualDisplay("Ibra Dive",m.widthPixels,m.heightPixels,m.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,null);
   return true;
  }catch(RuntimeException e){stop();return false;}
 }
 static synchronized Bitmap latest(){
  if(reader==null)return null;
  Image i=null;
  try{
   i=reader.acquireLatestImage();
   // A still screen sends no new frame.
   if(i==null)return last;
   Image.Plane p=i.getPlanes()[0];ByteBuffer b=p.getBuffer();
   int w=i.getWidth(),h=i.getHeight(),row=p.getRowStride()/p.getPixelStride();
   Bitmap wide=Bitmap.createBitmap(row,h,Bitmap.Config.ARGB_8888);wide.copyPixelsFromBuffer(b);
   return last=row==w?wide:Bitmap.createBitmap(wide,0,0,w,h);
  }catch(RuntimeException e){return last;}
  finally{if(i!=null)i.close();}
 }
 static synchronized void stop(){
  if(display!=null)display.release();if(reader!=null)reader.close();if(share!=null)share.stop();
  display=null;reader=null;share=null;last=null;
 }
}
