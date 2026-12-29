package io.github.ibrata2.dive;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;

/** The app itself: setup, the call and the choices. */
public class Main extends Activity {
 static final String VERSION=Build2.VERSION,SITE="https://ibraprogram.netlify.app/";
 static Main shown;static boolean front;
 private final ArrayDeque<String> trail=new ArrayDeque<>();
 private String page="home";private LinearLayout body;private Mark mark;private TextView state,talk;private ScrollView scroll;private EditText input;
 private final Runnable watch=this::sync;private final Handler main=new Handler(Looper.getMainLooper());
 private String drawn="",update="";

 static String t(String ar,String en){return Store.t(ar,en);}
 static String kind(Context c){
  String p=c.getPackageName();
  if(p.endsWith(".tv"))return "tv";if(p.endsWith(".car"))return "car";
  int m=c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_TYPE_MASK;
  return m==Configuration.UI_MODE_TYPE_TELEVISION||c.getPackageManager().hasSystemFeature("android.software.leanback")?"tv":"phone";
 }
 static boolean allowed(Context c,String p){return Build.VERSION.SDK_INT<23||c.checkSelfPermission("android.permission."+p)==PackageManager.PERMISSION_GRANTED;}
 static boolean controls(){return Hands.on!=null;}
 static boolean prepared(Context c){return controls()&&(allowed(c,"RECORD_AUDIO")||Store.on("nomic",false));}

 protected void onCreate(Bundle b){
  super.onCreate(b);Store.open(this);if(Build2.TEST)Store.put("lang","ar");
  Ui.big=kind(this).equals("car")?1.18f:kind(this).equals("tv")?1.1f:1;
  getWindow().setStatusBarColor(Ui.GROUND);getWindow().setNavigationBarColor(Ui.GROUND);
  if(b!=null){page=b.getString("page","home");}
  else if(!Store.on("setup",false))page="setup";
  draw();take(getIntent());
 }
 protected void onSaveInstanceState(Bundle b){b.putString("page",page);super.onSaveInstanceState(b);}
 protected void onNewIntent(Intent i){super.onNewIntent(i);take(i);}
 private void take(Intent i){
  Uri u=i==null?null:i.getData();
  if(u!=null&&"ibradive".equals(u.getScheme())){
   i.setData(null);final String code=u.getQueryParameter("code");toast(t("جارٍ الربط…","Connecting…"));
   new Thread(()->{boolean ok=Brain.finishLogin(code);runOnUiThread(()->{toast(ok?t("تم ربط OpenRouter","OpenRouter is connected"):t("ما كمل تسجيل الدخول. جرّب مرة ثانية.","The sign-in didn’t finish. Try again."));draw();});}).start();
  }
  if(Build2.TEST&&i!=null&&i.hasExtra("say")){
   // Only in builds for tests, never in a release.
   Store.put("brain","custom");Store.put("custom.base",i.getStringExtra("base"));Store.put("model.custom","test-model");Store.put("setup",true);Store.put("speak",false);
   final String say=i.getStringExtra("say");
   if(Call.now==null)startActivity(new Intent(this,Start.class));
   main.postDelayed(()->{if(Call.now!=null)Call.now.typed(say);},i.getIntExtra("wait",1800));go("home");
  }
 }
 protected void onResume(){super.onResume();shown=this;front=true;Call.watchers.add(watch);drawn="";sync();panel();}
 protected void onPause(){super.onPause();front=false;shown=null;Call.watchers.remove(watch);panel();}
 private void panel(){Hands h=Hands.on;if(h!=null&&h.panel!=null)h.panel.refresh();}
 public void onRequestPermissionsResult(int q,String[] p,int[] g){super.onRequestPermissionsResult(q,p,g);draw();}
 public void onBackPressed(){if(!trail.isEmpty()){page=trail.pop();draw();}else if(!page.equals("home")&&Store.on("setup",false)){page="home";draw();}else super.onBackPressed();}
 private void go(String p){if(p.equals("home"))trail.clear();else trail.push(page);page=p;draw();}
 private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 private void leave(Intent i,String otherwise){try{startActivity(i);}catch(RuntimeException e){toast(otherwise);}}
 private void web(String u){leave(new Intent(Intent.ACTION_VIEW,Uri.parse(u)),u);}
 private int dp(float v){return Ui.dp(this,v);}
 private boolean wide(){Configuration c=getResources().getConfiguration();return c.screenWidthDp>c.screenHeightDp&&c.screenWidthDp>=560;}

 // MARK: Drawing

 private void draw(){
  mark=null;state=talk=null;input=null;scroll=null;
  FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Ui.GROUND);
  root.setLayoutDirection(Store.arabic()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);root.setFitsSystemWindows(true);
  if(page.equals("home"))home(root);else{
   LinearLayout all=Ui.column(this);root.addView(all,-1,-1);
   if(!page.equals("setup")){
    LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(12),dp(8),dp(12),0);
    TextView back=Ui.bold(Ui.text(this,Store.arabic()?"›":"‹",30,Ui.INK));back.setGravity(Gravity.CENTER);back.setBackground(Ui.touch(this,0,24));Ui.plain(back);back.setFocusable(true);back.setClickable(true);back.setContentDescription(t("رجوع","Back"));back.setOnClickListener(v->onBackPressed());
    bar.addView(back,dp(48),dp(48));all.addView(bar);
   }
   scroll=new ScrollView(this);body=Ui.column(this);body.setPadding(dp(20),dp(4),dp(20),dp(40));
   FrameLayout mid=new FrameLayout(this);FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels,dp(620)),-2,Gravity.CENTER_HORIZONTAL);
   mid.addView(body,p);scroll.addView(mid,-1,-2);all.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
   switch(page){case "setup":setup();break;case "settings":settings();break;case "ai":ai();break;case "models":models();break;case "help":help();break;case "about":about();break;case "start":startWays();break;}
  }
  setContentView(root);drawn=sign();sync();
 }
 private String sign(){return page+controls()+(Call.now!=null)+allowed(this,"RECORD_AUDIO")+Brain.ready()+(Call.now!=null&&Call.now.question!=null);}
 private void title(String s,String words){
  TextView a=Ui.bold(Ui.text(this,s,28,Ui.INK));a.setLetterSpacing(Store.arabic()?0:-.02f);body.addView(a);
  if(words!=null){Ui.gap(body,8);body.addView(Ui.text(this,words,16,Ui.DETAIL));}
 }

 // MARK: Call

 private void home(FrameLayout root){
  boolean wide=wide(),live=Call.now!=null;String k=kind(this);
  LinearLayout all=new LinearLayout(this);all.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);all.setPadding(dp(20),dp(12),dp(20),dp(16));root.addView(all,-1,-1);
  LinearLayout stage=Ui.column(this);stage.setGravity(Gravity.CENTER);
  mark=new Mark(this,true);
  int room=Math.min(getResources().getDisplayMetrics().widthPixels,getResources().getDisplayMetrics().heightPixels),size=Math.min(dp(220),(int)(room*(wide?.42f:.46f)));
  mark.setOnClickListener(v->toggle());mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);stage.addView(mark,size,size);Ui.gap(stage,wide?6:16);
  state=Ui.bold(Ui.text(this,"",22,Ui.INK));state.setGravity(Gravity.CENTER);state.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);state.setMaxLines(4);stage.addView(state,-1,-2);
  LinearLayout side=Ui.column(this);
  if(wide){all.addView(stage,new LinearLayout.LayoutParams(0,-1,1));all.addView(new View(this),dp(22),1);all.addView(side,new LinearLayout.LayoutParams(0,-1,1));side.setGravity(Gravity.CENTER_VERTICAL);}
  else{all.addView(stage,new LinearLayout.LayoutParams(-1,0,1));all.addView(side,-1,-2);}

  Call c=Call.now;
  if(c!=null&&c.question!=null){
   LinearLayout q=Ui.group(side,null);q.setPadding(dp(18),dp(16),dp(18),dp(16));q.addView(Ui.bold(Ui.text(this,c.question,18,Ui.INK)));Ui.gap(q,12);
   LinearLayout r=new LinearLayout(this);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMarginStart(dp(10));
   r.addView(Ui.button(this,t("سماح","Allow"),0,()->c.allow(true)),new LinearLayout.LayoutParams(0,-2,1));TextView no=Ui.button(this,t("عدم السماح","Don’t allow"),1,()->c.allow(false));r.addView(no,p);q.addView(r);if(k.equals("tv"))no.post(no::requestFocus);Ui.gap(side,12);
  }else if(live){
   ScrollView s=new ScrollView(this);Ui.plain(s);talk=Ui.text(this,"",16,Ui.DETAIL);s.addView(talk);side.addView(s,new LinearLayout.LayoutParams(-1,wide?0:dp(150),wide?1:0));Ui.gap(side,10);scroll=s;
  }else{
   LinearLayout g=Ui.group(side,t("جرّب تكول","Try saying"));
   String[][] all3=k.equals("car")?new String[][]{{"وديني إلى الكرادة","Take me to the airport"},{"شغل يوتيوب ودور على كاظم الساهر","Play Fairuz on YouTube"},{"عل الصوت","Volume up"}}:
    k.equals("tv")?new String[][]{{"افتح يوتيوب ودور على قناة الأخبار","Open YouTube and find the news"},{"شغل أول فيديو","Play the first video"},{"افتح إعدادات الواي فاي","Open Wi-Fi settings"}}:
    new String[][]{{"راسل علي بالواتساب كله أتأخر ١٠ دقايق","Text Sam that I’m ten minutes late"},{"دورلي على مطعم قريب مفتوح هسه","Find a coffee shop open near me"},{"شغل فيديو طبخ باليوتيوب","Play a cooking video on YouTube"}};
   for(String[] s:all3){final String w=t(s[0],s[1]);Ui.row(g,"“"+w+"”",null,null,()->{if(Call.now==null)toggle();main.postDelayed(()->{if(Call.now!=null)Call.now.typed(w);},900);});if(wide&&room<dp(420)&&g.getChildCount()>=3)break;}
   Ui.gap(side,14);
  }
  if(live){
   input=new EditText(this);input.setHint(t("أو اكتب طلبك هنا","Or type your request"));input.setHintTextColor(Ui.DETAIL);input.setTextColor(Ui.INK);input.setTextSize(17*Ui.big);input.setSingleLine();input.setImeOptions(EditorInfo.IME_ACTION_SEND|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
   Ui.plain(input);input.setBackground(Ui.touch(this,Ui.SURFACE,26));input.setPadding(dp(20),dp(12),dp(20),dp(12));input.setMinHeight(dp(52*Ui.big));input.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
   input.setOnEditorActionListener((v,a,e)->{Call n=Call.now;if(n!=null)n.typed(input.getText().toString());input.setText("");return true;});side.addView(input,-1,-2);Ui.gap(side,12);
  }
  TextView b=Ui.button(this,live?t("إيقاف","Stop"):t("ابدأ","Start"),live?1:0,this::toggle);side.addView(b,-1,-2);if(k.equals("tv")&&!(live&&c.question!=null))b.requestFocus();
  if(!live){
   LinearLayout r=new LinearLayout(this);r.addView(Ui.button(this,t("شلون يشتغل","How it works"),2,()->go("help")),new LinearLayout.LayoutParams(0,-2,1));r.addView(Ui.button(this,t("الإعدادات","Settings"),2,()->go("settings")),new LinearLayout.LayoutParams(0,-2,1));side.addView(r,-1,-2);
  }
 }
 private void toggle(){
  if(Call.now!=null){Call.now.end("");return;}
  if(!prepared(this)){go("setup");return;}
  startActivity(new Intent(this,Start.class));
 }
 void level(float v){if(mark!=null)mark.level(v);}
 private void sync(){
  if(!sign().equals(drawn)){draw();return;}
  if(!page.equals("home")||state==null)return;
  Call c=Call.now;
  if(c==null){state.setText(!Call.lastWords.isEmpty()?Call.lastWords:t("كول شتريد، وهو يسويه","Say what you need"));mark.mood(0);return;}
  state.setText(Panel.line(c));mark.mood(c.stage==Agent.Stage.THINKING||c.stage==Agent.Stage.ACTING?2:1);
  if(talk!=null){
   StringBuilder s=new StringBuilder();List<Call.Line> l=Call.lines;
   for(int i=Math.max(0,l.size()-30);i<l.size();i++)s.append(l.get(i).mine?t("أنت: ","You: "):t("\u200fDive\u200f: ","Dive: ")).append(l.get(i).text).append('\n');
   if(s.length()==0)s.append(t("اطلع لأي تطبيق وتكلّم. يبقى يسمعك ويشتغل لحد ما توقفه.","Go to any app and talk. It keeps listening until you stop it."));
   if(!s.toString().contentEquals(talk.getText())){talk.setText(s);scroll.post(()->{if(scroll!=null)scroll.fullScroll(View.FOCUS_DOWN);});}
  }
 }

 // MARK: Setup

 private void step(int n,boolean done,String name,String words,String go,Runnable act){
  LinearLayout g=Ui.group(body,null);g.setPadding(dp(18),dp(16),dp(18),dp(16));
  TextView a=Ui.bold(Ui.text(this,(done?"✓  ":n+"  ")+name,18,done?Ui.GOOD:Ui.INK));g.addView(a);
  if(!done){Ui.gap(g,6);g.addView(Ui.text(this,words,15,Ui.DETAIL));if(go!=null){Ui.gap(g,12);g.addView(Ui.button(this,go,0,act),-1,-2);}}
 }
 private void setup(){
  Ui.gap(body,14);Mark m=new Mark(this,true);body.addView(m,dp(84),dp(84));Ui.gap(body,8);
  title(t("جهازك يمشي بصوتك","Your device, by voice"),t("كول شتريد، وIbra Dive يفتح التطبيقات ويضغط ويكتب بدالك. ثلاث خطوات مرة وحدة.","Say what you need. Ibra Dive opens apps, taps and types for you. Three steps, once."));
  boolean mic=allowed(this,"RECORD_AUDIO"),ctl=controls();
  String lock=Build.VERSION.SDK_INT>=33?t("\n\nإذا طلعت «إعداد مقيّد»: ارجع هنا، افتح «معلومات التطبيق»، اضغط ⋮ فوك واختار «السماح بالإعدادات المقيّدة»، وعيدها.","\n\nIf it says Restricted setting: come back, open App info, tap ⋮ and choose Allow restricted settings, then try again."):"";
  step(1,ctl,t("التحكم بالشاشة","Control the screen"),t("افتح إمكانية الوصول، اختار Ibra Dive وشغّله. بهاي يشوف الشاشة ويضغط. يشتغل بس وقت المكالمة.","Open Accessibility, choose Ibra Dive and turn it on. That lets it see and tap, only during a call.")+lock,
   t("افتح إمكانية الوصول","Open Accessibility"),()->leave(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),t("هذا الجهاز ما بيه صفحة إمكانية الوصول. افتحها من إعدادات النظام.","This device has no Accessibility page. Look for it in the system settings.")));
  if(!ctl&&Build.VERSION.SDK_INT>=33){Ui.gap(body,8);body.addView(Ui.button(this,t("معلومات التطبيق","App info"),2,()->leave(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())),"")),-1,-2);}
  step(2,mic,t("المايك","Microphone"),t("حتى يسمعك وأنت بأي تطبيق.","So it hears you in any app."),t("السماح بالمايك","Allow the microphone"),()->{
   if(Build.VERSION.SDK_INT<23)return;
   List<String> p=new ArrayList<>();p.add("android.permission.RECORD_AUDIO");if(Build.VERSION.SDK_INT>=33)p.add("android.permission.POST_NOTIFICATIONS");
   if(Store.on("askedMic",false)&&!shouldShowRequestPermissionRationale(p.get(0)))leave(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())),"");
   else{Store.put("askedMic",true);requestPermissions(p.toArray(new String[0]),2);}
  });
  step(3,Brain.ready(),t("الذكاء","The AI"),t("هو اللي يفهم طلبك ويقرا الشاشة. Gemini من كوكل بيه مفتاح مجاني، أو سجّل بـOpenRouter. بدونه تشتغل الأوامر البسيطة بس.","It understands you and reads the screen. Google Gemini has a free key, or sign in with OpenRouter. Without one, only simple commands work."),t("ربط الذكاء","Connect an AI"),()->go("ai"));
  Ui.gap(body,22);
  body.addView(Ui.button(this,ctl&&mic&&Brain.ready()?t("تم","Done"):t("كمّل بعدين","Finish later"),ctl&&mic&&Brain.ready()?0:1,()->{Store.put("setup",true);page="home";trail.clear();draw();}),-1,-2);
 }

 // MARK: Choices

 private void settings(){
  title(t("الإعدادات","Settings"),null);
  if(!controls()||!allowed(this,"RECORD_AUDIO")||!Brain.ready()){
   LinearLayout g=Ui.group(body,t("باقي عليك","To do"));Ui.row(g,t("كمّل الإعداد","Finish setup"),(!controls()?t("التحكم بالشاشة ","Screen control "):"")+(!allowed(this,"RECORD_AUDIO")?t("المايك ","Microphone "):"")+(!Brain.ready()?t("الذكاء","AI"):""),"›",()->go("setup"));
  }
  LinearLayout g=Ui.group(body,null);
  Ui.row(g,t("الذكاء","Your AI"),null,Brain.provider().id.equals("custom")?t("خاص","Custom"):Brain.provider().name,()->go("ai"));
  Ui.row(g,t("اللغة","Language"),null,t("العربية","English"),()->{Store.put("lang",Store.arabic()?"en":"ar");Call.lastWords="";draw();});
  Ui.toggle(g,t("يرد بالصوت","Speak replies"),null,"speak",true,null);
  if(Ears.has(this)){String e=Store.get("ears","auto");Ui.row(g,t("منو يسمعك","Who hears you"),Ears.byModel(this)?t("الموديل يحول صوتك لكتابة","The model writes down your voice"):t("خدمة الصوت بالجهاز","The device’s speech service"),null,()->{Store.put("ears",e.equals("ai")?"auto":"ai");draw();});}
  if(Build.VERSION.SDK_INT<30)Ui.toggle(g,t("يشوف صورة الشاشة","See a picture of the screen"),t("النظام يسألك كل مكالمة. بدونها يقرا أسماء الأزرار بس.","Android asks for each call. Off, it only reads the names of controls."),"pictures",true,null);
  if(kind(this).equals("car")){
   g=Ui.group(body,t("السيارة","Car"));
   Ui.toggle(g,t("التحكم بالشاشة عند الوقوف فقط","Work the screen only when stopped"),t("وأنت تمشي يبقى الطريق والصوت والأغاني. يحتاج GPS.","While moving, only navigation, volume and music work. Needs GPS."),"parked",false,()->{if(Store.on("parked",false)&&!allowed(this,"ACCESS_FINE_LOCATION"))requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION","android.permission.ACCESS_COARSE_LOCATION"},3);});
  }
  g=Ui.group(body,t("البداية من أي تطبيق","Start from any app"));
  if(!kind(this).equals("tv"))Ui.toggle(g,t("زر عائم","Floating button"),t("يبقى فوك التطبيقات. اضغطه وتكلّم.","Stays over other apps. Tap it and talk."),"bubble",false,this::panel);
  Ui.row(g,t("طرق ثانية","Other ways"),null,"›",()->go("start"));
  g=Ui.group(body,t("التطبيق","App"));
  Ui.row(g,t("شلون يشتغل","How it works"),null,"›",()->go("help"));
  Ui.row(g,t("البحث عن تحديث","Check for an update"),update.isEmpty()?null:update,VERSION,this::check);
  Ui.row(g,t("حول","About"),null,"›",()->go("about"));
 }
 private void ai(){
  title(t("الذكاء","Your AI"),t("صورة الشاشة وطلبك يروحون للخدمة اللي تختارها، بس وقت المكالمة.","Your screen and requests go to the service you choose, only during a call."));
  LinearLayout g=Ui.group(body,null);String at=Brain.provider().id;
  String[] notes={t("مفتاح مجاني من كوكل. الأفضل للبداية.","A free key from Google. Best to begin with."),t("أدق الموديلات، تدفع على كد الاستعمال.","The most accurate models. Pay as you go."),t("مفتاحك من OpenAI.","Your own OpenAI key."),t("أي خدمة متوافقة مع OpenAI، أو موديل على حاسبتك.","Any OpenAI-compatible service, or a model on your computer.")};
  for(int i=0;i<Brain.ALL.length;i++){final Brain.Provider p=Brain.ALL[i];Ui.row(g,p.id.equals("custom")?t("خاص","Custom"):p.name,notes[i],p.id.equals(at)?"●":"○",()->{Store.put("brain",p.id);int y=scroll.getScrollY();draw();scroll.post(()->scroll.scrollTo(0,y));});}
  final Brain.Provider p=Brain.provider();
  if(p.id.equals("openrouter")){Ui.gap(body,16);body.addView(Ui.button(this,Brain.ready()?t("تسجيل الدخول من جديد","Sign in again"):t("الدخول بحساب OpenRouter","Sign in with OpenRouter"),Brain.ready()?1:0,()->web(Brain.loginPage())),-1,-2);}
  g=Ui.group(body,Brain.ready()?t("موصول","Connected"):t("الربط","Connect"));g.setPadding(dp(18),dp(14),dp(18),dp(16));
  final EditText base=p.id.equals("custom")?field(g,t("العنوان، مثل http://192.168.1.5:11434/v1","Address, such as http://192.168.1.5:11434/v1"),Store.get("custom.base",""),false):null;
  final EditText model=p.id.equals("custom")?field(g,t("اسم الموديل","Model name"),Brain.model(),false):null;
  final EditText key=field(g,p.id.equals("custom")?t("المفتاح، إذا موجود","Key, if there is one"):Brain.key().isEmpty()?t("الصق المفتاح هنا","Paste the key here"):t("المفتاح محفوظ. الصق غيره للتبديل.","The key is saved. Paste another to replace it."),"",true);
  Ui.gap(g,12);final TextView[] b=new TextView[1];
  b[0]=Ui.button(this,t("حفظ وتجربة","Save and test"),0,()->{
   String k=key.getText().toString().replaceAll("[^!#-&(-~]|[`,;]","");if(!k.isEmpty())Store.secret(p.id,k);
   if(base!=null){Store.put("custom.base",base.getText().toString().trim());Store.put("model.custom",model.getText().toString().trim());}
   if(!Brain.ready()){toast(t("الصق المفتاح أول.","Paste the key first."));return;}
   b[0].setText(t("أجرّب…","Testing…"));b[0].setEnabled(false);
   new Thread(()->{String w;try{Brain.ask(new org.json.JSONArray().put(new org.json.JSONObject().put("role","user").put("content","Call reply with the word OK.")),Agent.tools(false));w=null;}catch(Exception e){w=e.getMessage();}
    final String why=w;runOnUiThread(()->{if(why==null)toast(t("يشتغل. كلشي جاهز.","It works. All set."));else if(!isFinishing())new AlertDialog.Builder(this,android.R.style.Theme_DeviceDefault_Dialog_Alert).setMessage(why).setPositiveButton(android.R.string.ok,null).show();if(why==null&&trail.contains("setup")){while(!page.equals("setup"))page=trail.pop();}draw();});}).start();
  });g.addView(b[0],-1,-2);
  if(!p.page.isEmpty()){Ui.gap(g,4);g.addView(Ui.button(this,p.id.equals("gemini")?t("جيب المفتاح المجاني من كوكل","Get the free key from Google"):t("افتح صفحة المفاتيح","Open the page for keys"),2,()->web(p.page)),-1,-2);}
  if(p.id.equals("gemini"))g.addView(Ui.text(this,t("بالخطة المجانية كوكل ممكن تستخدم اللي ترسله لتحسين خدماتها، وعدد الطلبات باليوم محدود.","On the free plan Google may use what you send to improve its services, and requests per day are limited."),13,Ui.DETAIL));
  if(!p.id.equals("custom")){g=Ui.group(body,t("الموديل","Model"));for(final String m:p.models)Ui.row(g,m.replaceFirst(".*/",""),null,m.equals(Brain.model())?"●":"○",()->{Store.put("model."+p.id,m);int y=scroll.getScrollY();draw();scroll.post(()->scroll.scrollTo(0,y));});
   if(!Arrays.asList(p.models).contains(Brain.model()))Ui.row(g,Brain.model(),null,"●",()->{});
   Ui.row(g,t("موديلات ثانية","Other models"),null,"›",()->go("models"));}
  if(!Brain.key().isEmpty()){g=Ui.group(body,null);Ui.row(g,t("مسح المفتاح من الجهاز","Remove the key from this device"),null,null,()->{Store.secret(p.id,"");draw();});}
 }
 private EditText field(LinearLayout g,String hint,String value,boolean secret){
  EditText e=new EditText(this);Ui.plain(e);e.setHint(hint);e.setText(value);e.setHintTextColor(Ui.DETAIL);e.setTextColor(Ui.INK);e.setTextSize(16*Ui.big);e.setSingleLine();
  e.setInputType(secret?InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
  e.setBackground(Ui.touch(this,Ui.SOFT,14));e.setPadding(dp(16),dp(13),dp(16),dp(13));e.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);Ui.gap(g,8);g.addView(e,-1,-2);return e;
 }
 private void models(){
  title(t("موديلات ثانية","Other models"),t("لازم الموديل يشوف الصور ويدعم الأدوات.","The model has to see pictures and support tools."));
  final TextView w=Ui.text(this,t("أجيب القائمة…","Getting the list…"),16,Ui.DETAIL);Ui.gap(body,14);body.addView(w);final String on=Brain.provider().id;
  new Thread(()->{List<String> l=null;String why="";try{l=Brain.models();}catch(Brain.Fail f){why=f.getMessage();}
   final List<String> all=l;final String no=why;runOnUiThread(()->{if(!page.equals("models"))return;if(all==null){w.setText(no);return;}body.removeView(w);LinearLayout g=Ui.group(body,null);for(final String m:all)Ui.row(g,m,null,null,()->{Store.put("model."+on,m);onBackPressed();});});}).start();
 }
 private void startWays(){
  title(t("البداية من أي تطبيق","Start from any app"),t("اضغط مرة يبدأ، ومرة يوقف.","Press once to start and again to stop."));
  LinearLayout g=Ui.group(body,null);
  if(!kind(this).equals("tv")){
   Ui.row(g,t("الإعدادات السريعة","Quick Settings"),t("انزل الستارة، اضغط القلم، واسحب Ibra Dive وية الأزرار.","Pull down the shade, tap the pencil and drag Ibra Dive to your tiles."),null,null);
  }
  Ui.row(g,t("المساعد الأساسي","Default assistant"),kind(this).equals("car")?t("خلي Ibra Dive هو المساعد، ويشتغل من زر الصوت بالدركسون إذا شاشتك تدعمه.","Make Ibra Dive the assistant. If your screen supports it, the voice key on the wheel starts it."):t("خلي Ibra Dive هو المساعد، ويشتغل بضغطة طويلة على الهوم أو زر الطاقة.","Make Ibra Dive the assistant and start it with a long press on Home or the power key."),"›",()->leave(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),t("هاي الصفحة ما موجودة بجهازك.","This device doesn’t have that page.")));
 }
 private void help(){
  title(t("شلون يشتغل","How it works"),null);LinearLayout g=Ui.group(body,null);
  Ui.row(g,t("ابدأ","Start"),t("اضغط ابدأ واطلع لأي تطبيق. الشريط الأسود فوك يكلك هو شديسوي.","Tap Start and go to any app. The dark bar on top says what it’s doing."),null,null);
  Ui.row(g,t("تكلّم","Talk"),t("كول الطلب مرة وحدة كامل. يقرا الشاشة، يضغط ويكتب لحد ما يخلص. طلب جديد يلغي القديم.","Say the whole request. It reads the screen, taps and types until it’s done. A new request replaces the old one."),null,null);
  Ui.row(g,t("وقفه","Stop"),t("كول «وقف» يترك الطلب، أو «مع السلامة» تنتهي المكالمة. تنتهي وحدها بعد دقيقتين سكوت.","Say “stop” to drop a request, or “goodbye” to end the call. It ends by itself after two quiet minutes."),null,null);
  g=Ui.group(body,t("أشياء لازم تعرفها","Good to know"));
  Ui.row(g,t("يسألك قبل الدفع","It asks before paying"),t("وقبل الحذف أو الإرسال إذا ما طلبته. هاي تعليمات للذكاء، فخلي عينك على الشاشة.","And before deleting or sending something you didn’t ask for. These are instructions to an AI, so keep an eye on it."),null,null);
  Ui.row(g,t("كلمات السر","Passwords"),t("ما يكتبها ولا يقراها. اكتبها أنت.","It never types or reads them. You do."),null,null);
  Ui.row(g,t("شنو ينرسل","What is sent"),t("صورة الشاشة وأسماء الأزرار وطلبك، للخدمة اللي اخترتها. لا تفتح أشياء خاصة وقت المكالمة.","The screen, the names of its controls and your request, to the service you chose. Keep private things off the screen."),null,null);
  Ui.row(g,t("تطبيقات البنوك","Banking apps"),t("بعضها يخفي صورته أو يوقف إذا إمكانية الوصول شغالة. طفيها من الإعدادات إذا احتجت.","Some hide their picture or refuse to run while an accessibility service is on. Turn it off if you need to."),null,null);
 }
 private void about(){
  Mark m=new Mark(this,true);body.addView(m,dp(96),dp(96));Ui.gap(body,8);title("Ibra Dive",t("برمجة وتطوير ابراهيم الخزرجي","Developed by Ibrahim Alkhazraji")+"\n"+t("الإصدار ","Version ")+VERSION);
  LinearLayout g=Ui.group(body,null);
  Ui.row(g,t("موقع تطبيقاتي","My apps"),"ibraprogram.netlify.app","›",()->web(SITE));
  Ui.row(g,"Telegram","t.me/ibraprogram","›",()->web("https://t.me/ibraprogram"));
  Ui.row(g,"TikTok","@ibraprogram","›",()->web("https://www.tiktok.com/@ibraprogram"));
  g=Ui.group(body,t("المصدر المفتوح","Open source"));
  Ui.row(g,"Mobile Dive",t("هذا التطبيق مبني على فكرة وتعليمات Mobile Dive للآيفون، من PallavAg. رخصة Apache 2.0. مستقل عن Google وOpenAI وApple.","Based on the design and instructions of Mobile Dive for iPhone by PallavAg, Apache 2.0. Not affiliated with Google, OpenAI or Apple."),"›",()->web("https://github.com/PallavAg/mobile-dive"));
 }
 private void check(){
  update=t("أفحص…","Checking…");draw();
  new Thread(()->{String w;java.net.HttpURLConnection c=null;
   try{
    c=(java.net.HttpURLConnection)new java.net.URL("https://api.github.com/repos/ibrata2/ibra-dive/releases/latest").openConnection();c.setConnectTimeout(8000);c.setReadTimeout(8000);
    if(c.getResponseCode()!=200)w=t("آخر الإصدارات بموقع تطبيقاتي","See my apps site for the latest version");
    else{int[] a=parts(new org.json.JSONObject(Brain.read(c.getInputStream())).getString("tag_name")),b=parts(VERSION);int d=0;for(int i=0;i<3&&d==0;i++)d=a[i]-b[i];w=d>0?t("أكو إصدار جديد. حمّله من موقع تطبيقاتي.","There’s a new version on my apps site."):t("نسختك هي الأحدث","You have the latest version");}
   }catch(Exception e){w=t("ما كدرت أفحص. شوف الإنترنت.","Couldn’t check. Look at your internet.");}
   finally{if(c!=null)c.disconnect();}
   final String s=w;runOnUiThread(()->{update=s;if(page.equals("settings"))draw();});}).start();
 }
 private static int[] parts(String v){String[] p=v.replaceAll("[^0-9.]","").split("[.]");int[] n=new int[3];for(int i=0;i<3&&i<p.length;i++)n[i]=Integer.parseInt(p[i]);return n;}
}
