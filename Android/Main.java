package io.github.ibrata2.dive;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.net.Uri;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import java.util.ArrayList;
public class Main extends Activity {
 TextView status; EditText input; LinearLayout list; boolean english;
 boolean car, onlyStopped, visible, tracking;
 long firstFix=-1,lastFix=-1;
 TextView motion;
 final Handler timer=new Handler(Looper.getMainLooper());
 final Runnable expire=()->{resetSpeed();refresh();};
 final android.location.LocationListener gps=new android.location.LocationListener(){
  public void onLocationChanged(android.location.Location l){
   if(!tracking||!visible||!onlyStopped)return;
   long now=SystemClock.elapsedRealtime(),t=l.getElapsedRealtimeNanos()/1000000;
   if(t<=lastFix||now-t>3000||t>now)return;
   boolean reliable=l.hasSpeed()&&l.hasAccuracy()&&l.getAccuracy()<=20
     &&(Build.VERSION.SDK_INT<26||!l.hasSpeedAccuracy()||l.getSpeedAccuracyMetersPerSecond()<=1.0f);
   if(!reliable||!(l.getSpeed()>=0&&l.getSpeed()<0.5f))firstFix=-1;
   else if(firstFix<0||t-lastFix>3000)firstFix=t;
   lastFix=t;
   timer.removeCallbacks(expire);timer.postDelayed(expire,3001-(now-t));refresh();
  }
  public void onProviderDisabled(String provider){resetSpeed();refresh();}
  public void onProviderEnabled(String provider){}
  public void onStatusChanged(String p,int s,Bundle b){}
 };
 void resetSpeed(){timer.removeCallbacks(expire);firstFix=lastFix=-1;}
 boolean unlocked(){
  return !onlyStopped||(tracking&&firstFix>=0&&lastFix-firstFix>=5000&&SystemClock.elapsedRealtime()-lastFix<=3000);
 }
 void refresh(){
  if(!car)return;
  boolean ok=unlocked();
  motion.setText(!onlyStopped?"التشغيل دائماً • للسائق أثناء السير استخدم الملاحة الصوتية فقط":
   ok?"توقف حسب GPS • تأكد من ركن السيارة":"الأوامر مقفلة لحين رصد توقف ٥ ثوانٍ. يلزم GPS وموقع دقيق.");
  for(int i=list.indexOfChild(motion)+1;i<list.getChildCount();i++){
   View v=list.getChildAt(i);
   if(v instanceof Button||v instanceof EditText){v.setEnabled(ok);v.setAlpha(ok?1f:0.4f);}
  }
 }
 void stopTracking(){
  if(tracking)try{((android.location.LocationManager)getSystemService(LOCATION_SERVICE)).removeUpdates(gps);}catch(RuntimeException ignored){}
  tracking=false;resetSpeed();
 }
 void syncGPS(boolean ask){
  stopTracking();refresh();
  if(!onlyStopped||!visible)return;
  if(Build.VERSION.SDK_INT>=23&&checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")!=0){
   if(ask)requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION","android.permission.ACCESS_COARSE_LOCATION"},42);
   else motion.setText("الأوامر مقفلة. فعّل الموقع الدقيق أو أعد تفعيل الخيار لطلب الصلاحية.");
   return;
  }
  try{
   android.location.LocationManager lm=(android.location.LocationManager)getSystemService(LOCATION_SERVICE);
   lm.requestLocationUpdates("gps",1000,0,gps);tracking=true;
  }catch(RuntimeException e){motion.setText("لا تتوفر خدمة GPS. الأوامر مقفلة.");}
 }
 public void onRequestPermissionsResult(int id,String[] p,int[] g){
  super.onRequestPermissionsResult(id,p,g);if(id==42)syncGPS(false);
 }
 protected void onStart(){super.onStart();visible=true;if(car)syncGPS(false);}
 protected void onStop(){visible=false;if(car){stopTracking();refresh();}super.onStop();}
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView label(String s,int size,int color){
  TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
  v.setGravity(Gravity.CENTER);v.setPadding(0,dp(6),0,dp(6));list.addView(v);return v;
 }
 Button button(String name,View.OnClickListener click){
  Button b=new Button(this);b.setText(name);b.setAllCaps(false);b.setTextSize(18);
  b.setTextColor(Color.WHITE);b.setMinHeight(dp(54));b.setOnClickListener(click);
  b.setOnFocusChangeListener((v,f)->v.setBackgroundColor(f?0xffb51b34:0xff262936));
  b.setBackgroundColor(0xff262936);
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);list.addView(b,p);return b;
 }
 String device(){
  int m=getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK;
  if(m==Configuration.UI_MODE_TYPE_TELEVISION||getPackageManager().hasSystemFeature("android.software.leanback"))return "تلفزيون أو TV Box";
  if(m==Configuration.UI_MODE_TYPE_CAR||getPackageManager().hasSystemFeature("android.hardware.type.automotive"))return "شاشة سيارة";
  return getResources().getConfiguration().smallestScreenWidthDp>=600?"تابلت / شاشة كبيرة":"موبايل";
 }
 public void onCreate(Bundle state){
  super.onCreate(state);
  ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xff10111a);
  scroll.setFillViewport(true);list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);
  list.setGravity(Gravity.CENTER_HORIZONTAL);list.setPadding(dp(28),dp(40),dp(28),dp(48));scroll.addView(list);setContentView(scroll);
  ImageView icon=new ImageView(this);icon.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));list.addView(icon,dp(76),dp(76));
  label("Ibra Dive",30,Color.WHITE).setTypeface(Typeface.DEFAULT_BOLD);
  String type=getPackageName().substring(getPackageName().lastIndexOf('.')+1);
  String name=type.equals("tv")?"شاشة تلفزيون":type.equals("box")?"TV Box":type.equals("car")?"شاشة سيارة":type.equals("phone")?"موبايل":type.equals("tablet")?"تابلت":device();
  label(name+"  •  "+Build.MANUFACTURER+" "+Build.MODEL,18,0xffff8895);
  car=type.equals("car");
  if(car){
   SharedPreferences prefs=getSharedPreferences("drive",MODE_PRIVATE);
   onlyStopped=prefs.getBoolean("onlyStopped",false);
   Switch sw=new Switch(this);sw.setText("التشغيل عند الوقوف فقط   ");sw.setTextColor(Color.WHITE);sw.setTextSize(20);
   sw.setMinHeight(dp(56));sw.setChecked(onlyStopped);sw.setSaveEnabled(false);list.addView(sw);
   motion=label("",16,Color.YELLOW);
   sw.setOnCheckedChangeListener((v,on)->{
    onlyStopped=on;prefs.edit().putBoolean("onlyStopped",on).apply();syncGPS(true);
   });
  }else if(device().contains("سيارة"))label("استخدم التطبيق فقط والسيارة متوقفة",18,Color.YELLOW);
  label("التعرّف على الصوت عبر خدمة النظام وقد يتطلب الإنترنت. مايك الريموت يعمل إذا أتاحه النظام.",15,0xffc5c9db);
  status=label("جرّب «افتح يوتيوب» أو «ابحث عن بغداد»",18,Color.WHITE);
  if(car)status.setText("جرّب «وديني إلى الكرادة»");
  Button voice=button("تكلّم  •  المايك",v->listen());
  button("العربية  /  English",v->{english=!english;status.setText(english?"English":"العربية");});
  input=new EditText(this);input.setHint("اكتب أمر هنا");input.setHintTextColor(Color.LTGRAY);input.setTextColor(Color.WHITE);input.setSingleLine();list.addView(input,-1,-2);
  input.setOnEditorActionListener((v,i,e)->{run(input.getText().toString());return true;});
  button("تنفيذ",v->run(input.getText().toString()));
  for(String s:new String[]{"يوتيوب","الخرائط","الإعدادات","واي فاي","المتصفح"})button(s,v->run(s));
  button("البحث عن تحديث • "+VERSION,v->checkUpdate());
  button("فتح آخر إصدار على GitHub",v->{
   if(!unlocked())return;
   try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(LATEST)));}
   catch(RuntimeException ex){status.setText(LATEST);}
  });
  voice.requestFocus();
 }
 static final String VERSION="1.1.0";
 static final String LATEST="https://github.com/ibrata2/ibra-dive/releases/latest";
 boolean checking;
 void checkUpdate(){
  if(checking||!unlocked())return;
  checking=true;status.setText("جارٍ البحث عن تحديث…");
  new Thread(()->{
   String message;
   java.net.HttpURLConnection c=null;
   try{
    c=(java.net.HttpURLConnection)new java.net.URL("https://api.github.com/repos/ibrata2/ibra-dive/releases/latest").openConnection();
    c.setConnectTimeout(7000);c.setReadTimeout(7000);c.setUseCaches(false);
    c.setRequestProperty("User-Agent","IbraDive/"+VERSION);
    int code=c.getResponseCode();
    if(code==404||code==403||code==401)message="للمستودع الخاص افتح الإصدارات وسجّل الدخول للمقارنة";
    else if(code!=200)message="تعذّر الفحص. جرّب فتح الإصدارات";
    else {
     java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(c.getInputStream(),"UTF-8"));
     StringBuilder body=new StringBuilder();String line;
     while((line=reader.readLine())!=null)body.append(line);
     reader.close();
     String tag=new org.json.JSONObject(body.toString()).getString("tag_name").replaceFirst("^v","");
     if(!tag.matches("[0-9]+[.][0-9]+[.][0-9]+"))throw new Exception();
     String[] a=tag.split("[.]"),b=VERSION.split("[.]");int diff=0;
     for(int i=0;i<3&&diff==0;i++)diff=Integer.compare(Integer.parseInt(a[i]),Integer.parseInt(b[i]));
     message=diff>0?"متوفر إصدار "+tag+" • افتح الإصدارات للتحميل":"نسختك محدّثة";
    }
   }catch(Exception e){message="تعذّر التحقق. افحص الاتصال أو افتح الإصدارات";}
   finally{if(c!=null)c.disconnect();}
   final String note=message;
   runOnUiThread(()->{checking=false;if(!isDestroyed())status.setText(note+" • المثبّت "+VERSION);});
  }).start();
 }
 void listen(){
  if(!unlocked()){refresh();return;}
  Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE,english?"en-US":"ar-IQ")
    .putExtra(RecognizerIntent.EXTRA_PROMPT,"Ibra Dive");
  try{startActivityForResult(i,7);}catch(RuntimeException e){status.setText("خدمة الصوت غير متوفرة. استخدم الأزرار أو الكتابة.");}
 }
 protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);
  if(code!=7)return;
  ArrayList<String> words=data==null?null:data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
  if(result==RESULT_OK&&words!=null&&!words.isEmpty()){input.setText(words.get(0));run(words.get(0));}
  else status.setText("لم أستلم صوتاً. جرّب مرة ثانية أو اكتب الأمر.");
 }
 void run(String raw){
  if(!unlocked()){refresh();status.setText("بعد تأكيد التوقف اضغط تنفيذ لإعادة المحاولة");return;}
  String q=raw.trim().toLowerCase(java.util.Locale.ROOT).replace('إ','ا').replace('أ','ا').replaceFirst("^(افتح|شغل|open|launch) +","");
  if(car&&q.matches("(خذني الى|وديني الى|وديني|navigate to) +.+")){
   String dest=q.replaceFirst("^(خذني الى|وديني الى|وديني|navigate to) +","");
   try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("google.navigation:q="+Uri.encode(dest))));}
   catch(RuntimeException e){status.setText("لم أجد تطبيق ملاحة متوافق");}return;
  }
  Intent i;
  if(q.matches("(ال)?اعدادات|settings"))i=new Intent(Settings.ACTION_SETTINGS);
  else if(q.matches("واي فاي|الواي فاي|wifi|wi-fi"))i=new Intent(Settings.ACTION_WIFI_SETTINGS);
  else {
   String u;
   if(q.matches("(ال)?يوتيوب|يو تيوب|youtube")){
    for(String pkg:new String[]{"com.google.android.youtube.tv","com.google.android.youtube"}){
     Intent app=getPackageManager().getLaunchIntentForPackage(pkg);
     if(app==null)app=getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
     if(app!=null)try{startActivity(app);return;}catch(RuntimeException ignored){}
    }
    u="https://www.youtube.com/";
   }else if(q.matches("(ال)?خرائط|maps"))u="https://maps.google.com/";
   else if(q.matches("(ال)?متصفح|browser"))u="https://www.google.com/";
   else if(q.matches("(ابحث عن|بحث عن|search for|search) +.+"))u="https://www.google.com/search?q="+Uri.encode(q.replaceFirst("^(ابحث عن|بحث عن|search for|search) +",""));
   else{status.setText("الأمر غير مدعوم. اختر أحد الأزرار أو قل «ابحث عن» ثم الموضوع.");return;}
   i=new Intent(Intent.ACTION_VIEW,Uri.parse(u));
  }
  try{startActivity(i);}catch(RuntimeException e){status.setText("هذا الجهاز لا يوفّر تطبيقاً مناسباً لهذا الأمر.");}
 }
}
