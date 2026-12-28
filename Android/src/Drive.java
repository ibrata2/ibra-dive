package io.github.ibrata2.dive;
import android.content.*;
import android.location.*;
import android.os.*;

/** For a car: with "only when stopped" on, the screen is worked only after five still seconds. */
final class Drive implements LocationListener {
 private final Context c;private long first=-1,last=-1;private boolean tracking;
 Drive(Context c){this.c=c;}
 void start(){
  if(!Store.on("parked",false))return;
  try{((LocationManager)c.getSystemService(Context.LOCATION_SERVICE)).requestLocationUpdates("gps",1000,0,this,Looper.getMainLooper());tracking=true;}catch(RuntimeException ignored){}
 }
 void stop(){if(tracking)try{((LocationManager)c.getSystemService(Context.LOCATION_SERVICE)).removeUpdates(this);}catch(RuntimeException ignored){}tracking=false;}
 /** Without a fresh, exact position it counts as moving. */
 boolean locked(){return Store.on("parked",false)&&!(tracking&&first>=0&&last-first>=5000&&SystemClock.elapsedRealtime()-last<=3000);}
 public void onLocationChanged(Location l){
  long now=SystemClock.elapsedRealtime(),t=l.getElapsedRealtimeNanos()/1000000;
  if(t<=last||now-t>3000||t>now)return;
  boolean exact=l.hasSpeed()&&l.hasAccuracy()&&l.getAccuracy()<=20&&(Build.VERSION.SDK_INT<26||!l.hasSpeedAccuracy()||l.getSpeedAccuracyMetersPerSecond()<=1);
  if(!exact||l.getSpeed()>=.5f)first=-1;else if(first<0||t-last>3000)first=t;
  last=t;
 }
 public void onProviderDisabled(String p){first=last=-1;}
 public void onProviderEnabled(String p){}
 public void onStatusChanged(String p,int s,Bundle b){}
}
