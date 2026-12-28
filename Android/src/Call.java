package io.github.ibrata2.dive;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.speech.tts.*;
import java.util.*;
import java.util.concurrent.*;

/** One call, from Start until Stop. It keeps the microphone while other apps are in front. */
public class Call extends Service implements Agent.Owner,Ears.Heard {
 static volatile Call now;
 /** Pages that show the call. */
 static final Set<Runnable> watchers=new CopyOnWriteArraySet<>();
 private static final Handler main=new Handler(Looper.getMainLooper());
 static void tell(){main.post(()->{for(Runnable r:watchers)r.run();});}
 static String lastWords="";

 Agent agent;private Ears ears;private TextToSpeech voice;private boolean talks;
 Agent.Stage stage=Agent.Stage.LISTENING;String words="",heard="";float level;
 String question;private volatile Boolean answer;private boolean asked;private int refused;
 final long began=SystemClock.elapsedRealtime();boolean deaf;
 static final class Line {final boolean mine;final String text;Line(boolean m,String t){mine=m;text=t;}}
 static final List<Line> lines=new CopyOnWriteArrayList<>();
 private Drive drive;

 static void start(Context c,int code,Intent share){
  if(now!=null)return;
  Intent i=new Intent(c,Call.class).putExtra("code",code);if(share!=null)i.putExtra("share",share);
  if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);
 }
 public IBinder onBind(Intent i){return null;}
 private Notification note(){
  NotificationManager m=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
  Notification.Builder b;
  if(Build.VERSION.SDK_INT>=26){m.createNotificationChannel(new NotificationChannel("call",Store.t("المكالمة","Call"),NotificationManager.IMPORTANCE_LOW));b=new Notification.Builder(this,"call");}
  else b=new Notification.Builder(this);
  int f=Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0;
  PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,Main.class),f),stop=PendingIntent.getService(this,2,new Intent(this,Call.class).setAction("stop"),f);
  return b.setSmallIcon(R.drawable.bars).setContentTitle(Store.t("Ibra Dive يسمعك","Ibra Dive is listening")).setContentText(Store.t("يشوف الشاشة ويتحكم بيها لحد ما توقفه","It sees and controls the screen until you stop it"))
   .setContentIntent(open).setOngoing(true).addAction(R.drawable.bars,Store.t("إيقاف","Stop"),stop).build();
 }
 public int onStartCommand(Intent i,int flags,int id){
  Store.open(this);
  if(i==null||"stop".equals(i.getAction())){if(now==this)end("");else stopSelf();return START_NOT_STICKY;}
  if(now!=null)return START_NOT_STICKY;
  boolean mic=Build.VERSION.SDK_INT<23||checkSelfPermission("android.permission.RECORD_AUDIO")==PackageManager.PERMISSION_GRANTED;
  Intent share=i.getParcelableExtra("share");
  try{
   if(Build.VERSION.SDK_INT>=30&&mic)startForeground(1,note(),ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
   else if(Build.VERSION.SDK_INT>=34)startForeground(1,note(),ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
   else if(Build.VERSION.SDK_INT==29&&share!=null)startForeground(1,note(),ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
   else startForeground(1,note());
  }catch(RuntimeException e){lastWords=Store.t("النظام منع البداية من الخلفية. افتح التطبيق وابدأ منه.","Android blocked a start from the background. Start from the app.");stopSelf();tell();return START_NOT_STICKY;}
  now=this;lastWords="";lines.clear();
  if(share!=null)Capture.start(this,i.getIntExtra("code",0),share);
  agent=new Agent(this,this);
  if(Main.kind(this).equals("car")){drive=new Drive(this);drive.start();}
  if(Store.on("speak",true))voice=new TextToSpeech(this,s->{
   if(s!=TextToSpeech.SUCCESS||voice==null)return;
   int l=voice.setLanguage(Store.arabic()?new Locale("ar"):Locale.US);talks=l>=0;
   voice.setOnUtteranceProgressListener(new UtteranceProgressListener(){
    public void onStart(String u){}
    public void onDone(String u){main.post(()->{if(ears!=null)ears.pause(false);});}
    public void onError(String u){onDone(u);}
   });
  });
  ears=new Ears(this,this);
  if(mic)ears.open();else{deaf=true;words=Store.t("المايك مطفي. اكتب طلبك.","The microphone is off. Type your request.");}
  Hands h=Hands.on;if(h!=null)h.panel.refresh();
  main.postDelayed(clock,5000);tell();
  return START_NOT_STICKY;
 }
 /** Two minutes without work end a call, like the original. */
 private final Runnable clock=new Runnable(){public void run(){
  if(now!=Call.this)return;
  if(question==null&&agent.idleFor()>120000){end(Store.t("سكتت المكالمة لأن ماكو طلب صار دقيقتين.","The call ended after two minutes without a request."));return;}
  main.postDelayed(this,5000);
 }};
 void end(String why){
  if(now!=this)return;
  now=null;lastWords=why;main.removeCallbacks(clock);
  answer=false;agent.stop();ears.close();Capture.stop();if(drive!=null)drive.stop();
  if(voice!=null){voice.stop();voice.shutdown();voice=null;}
  Hands h=Hands.on;if(h!=null)h.panel.refresh();
  stopForeground(true);stopSelf();tell();
 }
 public void onDestroy(){end("");super.onDestroy();}

 // MARK: The owner's side

 void typed(String w){w=w.trim();if(!w.isEmpty())take(w,true);}
 void allow(boolean yes){if(question!=null&&answer==null)answer=yes;}
 private void take(String w,boolean sure){
  heard="";lines.add(new Line(true,w));
  if(question!=null){Boolean yes=Agent.yesNo(w);if(yes!=null){allow(yes);tell();return;}}
  if(Agent.stops(w)&&agent.busy()){agent.stop();answer=false;stage(Agent.Stage.STOPPED,Store.t("وقفت","Stopped"));return;}
  if(Agent.ends(w)){end("");return;}
  answer=question!=null?Boolean.FALSE:null;
  asked=false;
  agent.request(w);tell();
 }
 public void part(String w){heard=w;if(!agent.busy())stage=Agent.Stage.HEARING;show();}
 public void whole(String w){if(w.isEmpty()){heard="";if(stage==Agent.Stage.HEARING)stage=Agent.Stage.LISTENING;show();}else take(w,false);}
 public void level(float v){level=v;Hands h=Hands.on;if(h!=null)h.panel.level(v);Main m=Main.shown;if(m!=null)m.level(v);}
 public void trouble(String w,boolean over){deaf|=over;words=w;lines.add(new Line(false,w));show();}
 private void show(){main.post(()->{Hands h=Hands.on;if(h!=null)h.panel.refresh();});tell();}

 // MARK: The agent's side

 public void stage(Agent.Stage s,String w){main.post(()->{
  if(now!=this)return;
  stage=s;words=w==null?"":w;show();
  if(s==Agent.Stage.DONE||s==Agent.Stage.STOPPED)main.postDelayed(()->{if(stage==s&&now==this){stage=Agent.Stage.LISTENING;words="";show();}},6000);
 });}
 public void say(String w){main.post(()->{
  if(w.isEmpty()||now!=this)return;
  asked=w.endsWith("?")||w.endsWith("؟");lines.add(new Line(false,w));
  if(voice!=null&&talks){ears.pause(true);if(voice.speak(w,TextToSpeech.QUEUE_FLUSH,null,"dive")!=TextToSpeech.SUCCESS)ears.pause(false);}
  tell();
 });}
 public boolean allow(String q) throws InterruptedException {
  answer=null;question=q;say(q);show();
  try{
   long end=SystemClock.uptimeMillis()+90000;
   while(answer==null&&SystemClock.uptimeMillis()<end&&now==this)Thread.sleep(50);
   return Boolean.TRUE.equals(answer);
  }finally{question=null;answer=null;show();}
 }
 public void hangUp(){main.post(()->end(""));}
 /** Hanging up right after a question would cut the owner off. */
 public boolean mayHangUp(){if(!asked||refused>=2)return true;refused++;return false;}
 public boolean locked(){return drive!=null&&drive.locked();}
}
