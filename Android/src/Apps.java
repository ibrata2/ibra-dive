package io.github.ibrata2.dive;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import java.util.*;

/** Installed apps by the names people say, in Arabic or English, and pages of Settings. */
final class Apps {
 private static final String[][] NAMES={
  {"youtube","يوتيوب","اليوتيوب","يو تيوب"},{"whatsapp","واتساب","الواتساب","واتس اب","واتس","الواتس"},
  {"instagram","انستقرام","انستغرام","الانستقرام","الانستغرام","انستا","الانستا","انستكرام"},{"facebook","فيسبوك","الفيسبوك","فيس بوك","الفيس"},
  {"telegram","تلكرام","تليكرام","التلكرام","التليكرام","تلغرام","تيليجرام","تلجرام"},{"tiktok","musically","تيك توك","التيك توك","تكتوك"},
  {"snapchat","سناب","السناب","سناب شات"},{"messenger","orca","مسنجر","الماسنجر","ماسنجر"},{"chrome","كروم","الكروم"},
  {"maps","خرائط","الخرائط","خرائط كوكل","كوكل ماب"},{"waze","ويز","الويز"},{"camera","كاميرا","الكاميرا"},
  {"gallery","photos","المعرض","الصور","معرض الصور","الاستوديو","photo"},{"settings","الاعدادات","اعدادات","الضبط","settings"},
  {"calculator","حاسبة","الحاسبة","حاسبه","الحاسبه"},{"clock","deskclock","الساعة","ساعة","المنبه","الساعه"},{"calendar","التقويم","تقويم"},
  {"vending","play store","بلي ستور","البلي ستور","المتجر","متجر بلي","بلاي ستور"},{"netflix","نتفلكس","نتفليكس"},{"spotify","سبوتيفاي"},
  {"dialer","phone","الهاتف","التلفون","الاتصال","الهاتف"},{"contacts","جهات الاتصال","الاسماء"},{"messaging","messages","الرسائل","المسجات","رسائل"},
  {"gmail","جيميل","الجيميل","البريد"},{"music","الموسيقى","موسيقى","الاغاني"},{"video","الفيديو","الفيديوهات"},{"radio","fm","الراديو","راديو"},
  {"files","filemanager","documentsui","الملفات","مدير الملفات"},{"browser","المتصفح","متصفح"},{"notes","keep","الملاحظات","المفكرة"},
  {"twitter","تويتر","اكس"},{"shahid","شاهد"},{"cinemana","سينمانا"},{"bluetooth","بلوتوث","البلوتوث"}
 };
 /** One spelling for the ways a word is written. */
 static String plain(String s){
  return s.toLowerCase(Locale.ROOT).replaceAll("[\u064B-\u065F\u0640]","").replaceAll("[إأآٱ]","ا").replace('ة','ه').replace('ى','ي').replace('گ','ك').replace('چ','ج')
   .replaceAll("[^\\p{L}\\p{N} ]"," ").replaceAll(" +"," ").trim();
 }
 static final class App {String label,pkg,activity;}
 static List<App> all(Context c){
  PackageManager pm=c.getPackageManager();LinkedHashMap<String,App> found=new LinkedHashMap<>();
  for(String kind:new String[]{Intent.CATEGORY_LAUNCHER,Intent.CATEGORY_LEANBACK_LAUNCHER})
   for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(kind),0)){
    if(found.containsKey(r.activityInfo.packageName))continue;
    App a=new App();a.pkg=r.activityInfo.packageName;a.activity=r.activityInfo.name;a.label=String.valueOf(r.loadLabel(pm));
    found.put(a.pkg,a);
   }
  return new ArrayList<>(found.values());
 }
 static App find(Context c,String said){
  String want=plain(said).replaceFirst("^(تطبيق|برنامج|app) ","").replaceFirst(" app$","");
  if(want.isEmpty())return null;
  String bare=want.replaceFirst("^ال","");
  Set<String> keys=new LinkedHashSet<>();keys.add(want);keys.add(bare);
  for(String[] row:NAMES)for(String n:row)if(plain(n).equals(want)||plain(n).equals(bare)){keys.addAll(Arrays.asList(row));break;}
  App best=null;int score=0;
  for(App a:all(c)){
   if(a.pkg.equals(c.getPackageName()))continue;
   String label=plain(a.label),pkg=a.pkg.toLowerCase(Locale.ROOT);int s=0;
   for(String k:keys){
    String p=plain(k);if(p.length()<2)continue;
    if(label.equals(p))s=Math.max(s,100);
    else if(label.startsWith(p+" ")||label.endsWith(" "+p))s=Math.max(s,70);
    else if(p.length()>3&&label.contains(p))s=Math.max(s,55);
    else if(p.length()>3&&p.matches("[a-z ]+")&&pkg.contains(p.replace(" ","")))s=Math.max(s,45);
   }
   if(s>score){score=s;best=a;}
  }
  return best;
 }
 static boolean open(Context c,String said){
  App a=find(c,said);
  if(a==null)return false;
  try{
   c.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(a.pkg,a.activity)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));return true;
  }catch(RuntimeException e){return false;}
 }
 static final String[][] PAGES={
  {"main",Settings.ACTION_SETTINGS,"الاعدادات","اعدادات"},{"wifi",Settings.ACTION_WIFI_SETTINGS,"واي فاي","الواي فاي","wifi","wi fi","الوايفاي","وايفاي"},
  {"bluetooth",Settings.ACTION_BLUETOOTH_SETTINGS,"بلوتوث","البلوتوث","bluetooth"},{"display",Settings.ACTION_DISPLAY_SETTINGS,"الشاشه","السطوع"},
  {"sound",Settings.ACTION_SOUND_SETTINGS,"الصوت"},{"apps",Settings.ACTION_APPLICATION_SETTINGS,"التطبيقات"},{"location",Settings.ACTION_LOCATION_SOURCE_SETTINGS,"الموقع"},
  {"battery",Intent.ACTION_POWER_USAGE_SUMMARY,"البطاريه"},{"storage",Settings.ACTION_INTERNAL_STORAGE_SETTINGS,"الخزن","الذاكره"},
  {"date",Settings.ACTION_DATE_SETTINGS,"التاريخ","الوقت"},{"language",Settings.ACTION_LOCALE_SETTINGS,"اللغه"},
  {"accessibility",Settings.ACTION_ACCESSIBILITY_SETTINGS,"امكانيه الوصول"},{"about",Settings.ACTION_DEVICE_INFO_SETTINGS,"حول الجهاز"},
  {"hotspot",Settings.ACTION_WIRELESS_SETTINGS,"نقطه الاتصال","الشبكه"}
 };
 static boolean page(Context c,String name){
  String want=plain(name);
  for(String[] p:PAGES)for(int i=0;i<p.length;i++)if(i!=1&&plain(p[i]).equals(want))return go(c,new Intent(p[1]));
  return false;
 }
 static boolean go(Context c,Intent i){try{c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return true;}catch(RuntimeException e){return false;}}
 static boolean web(Context c,String url){
  if(!url.matches("(?i)https?://.+"))url="https://"+url;
  Uri u=Uri.parse(url);
  return u.getHost()!=null&&u.getHost().contains(".")&&go(c,new Intent(Intent.ACTION_VIEW,u));
 }
 static boolean search(Context c,String words){return web(c,"https://www.google.com/search?q="+Uri.encode(words));}
 static boolean drive(Context c,String place){
  return go(c,new Intent(Intent.ACTION_VIEW,Uri.parse("google.navigation:q="+Uri.encode(place))))||
   go(c,new Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q="+Uri.encode(place))));
 }
}
