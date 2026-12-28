package io.github.ibrata2.dive;
import android.app.Activity;
import android.content.*;
import android.media.projection.MediaProjectionManager;
import android.os.*;

/** Starts or stops a call from any app without staying in front: the tile, the bubble, the assistant key and the car's voice key. */
public class Start extends Activity {
 protected void onCreate(Bundle b){
  super.onCreate(b);Store.open(this);
  if(Call.now!=null){Call.now.end("");finish();return;}
  if(!Main.prepared(this)){startActivity(new Intent(this,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));finish();return;}
  if(b!=null)return;
  if(Build.VERSION.SDK_INT<30&&Store.on("pictures",true)&&Brain.ready())
   try{startActivityForResult(((MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE)).createScreenCaptureIntent(),5);return;}catch(RuntimeException ignored){}
  Call.start(this,0,null);finish();
 }
 protected void onActivityResult(int q,int code,Intent d){
  // Without pictures it still works by the names of the controls.
  Call.start(this,code,code==RESULT_OK?d:null);finish();
 }
}
