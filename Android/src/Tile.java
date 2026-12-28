package io.github.ibrata2.dive;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.TileService;

public class Tile extends TileService {
 public void onStartListening(){android.service.quicksettings.Tile t=getQsTile();if(t!=null){t.setState(Call.now!=null?2:1);t.updateTile();}}
 public void onClick(){
  Intent i=new Intent(this,Start.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  if(Build.VERSION.SDK_INT>=34)startActivityAndCollapse(PendingIntent.getActivity(this,3,i,PendingIntent.FLAG_IMMUTABLE));else startActivityAndCollapse(i);
 }
}
