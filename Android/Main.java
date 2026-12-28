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
  if(type.equals("car")||device().contains("سيارة"))label("استخدم التطبيق فقط والسيارة متوقفة",18,Color.YELLOW);
  label("التعرّف على الصوت عبر خدمة النظام وقد يتطلب الإنترنت. مايك الريموت يعمل إذا أتاحه النظام.",15,0xffc5c9db);
  status=label("جرّب «افتح يوتيوب» أو «ابحث عن بغداد»",18,Color.WHITE);
  Button voice=button("تكلّم  •  المايك",v->listen());
  button("العربية  /  English",v->{english=!english;status.setText(english?"English":"العربية");});
  input=new EditText(this);input.setHint("اكتب أمر هنا");input.setHintTextColor(Color.LTGRAY);input.setTextColor(Color.WHITE);input.setSingleLine();list.addView(input,-1,-2);
  input.setOnEditorActionListener((v,i,e)->{run(input.getText().toString());return true;});
  button("تنفيذ",v->run(input.getText().toString()));
  for(String s:new String[]{"يوتيوب","الخرائط","الإعدادات","واي فاي","المتصفح"})button(s,v->run(s));
  voice.requestFocus();
 }
 void listen(){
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
  String q=raw.trim().toLowerCase(java.util.Locale.ROOT).replace('إ','ا').replace('أ','ا').replaceFirst("^(افتح|شغل|open|launch) +","");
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
