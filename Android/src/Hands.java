package io.github.ibrata2.dive;
import android.accessibilityservice.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import java.util.*;
import java.util.concurrent.*;

/** Eyes and hands: reads what is in front and does one step at a time, only during a call. */
public class Hands extends AccessibilityService {
 static volatile Hands on;
 private final Handler main=new Handler(Looper.getMainLooper());
 private volatile long changedAt;
 private long shotAt;
 Panel panel;

 protected void onServiceConnected(){on=this;panel=new Panel(this);panel.refresh();Call.tell();}
 public void onAccessibilityEvent(AccessibilityEvent e){
  if(e.getPackageName()!=null&&getPackageName().contentEquals(e.getPackageName()))return;
  changedAt=SystemClock.uptimeMillis();
 }
 public void onInterrupt(){}
 public boolean onUnbind(Intent i){gone();return super.onUnbind(i);}
 public void onDestroy(){gone();super.onDestroy();}
 private void gone(){if(on==this)on=null;if(panel!=null)panel.close();Call c=Call.now;if(c!=null)c.end(Store.t("توقفت خدمة التحكم.","The control service stopped."));Call.tell();}

 // MARK: Looking

 static final class Item {int id;AccessibilityNodeInfo node;Rect box;String label,kind;boolean secret;}
 static final class Look {
  final List<Item> items=new ArrayList<>();String app="",pkg="";Bitmap shot;int w,h;boolean hidden,own;
  Item item(int id){return id>0&&id<=items.size()?items.get(id-1):null;}
  /** The same page? Texts that tick, such as a clock, don't count for much. */
  boolean same(Look o){
   if(o==null||!pkg.equals(o.pkg))return false;
   Set<String> a=new HashSet<>(),b=new HashSet<>();
   for(Item i:items)a.add(i.label+i.box);for(Item i:o.items)b.add(i.label+i.box);
   int all=Math.max(a.size(),b.size());a.retainAll(b);
   return all==0||a.size()*10>=all*8;
  }
 }
 private Point size(){
  Point p=new Point();
  if(Build.VERSION.SDK_INT>=30){Rect r=((WindowManager)getSystemService(WINDOW_SERVICE)).getMaximumWindowMetrics().getBounds();p.set(r.width(),r.height());}
  else ((WindowManager)getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealSize(p);
  return p;
 }
 Look look(boolean picture){
  Look l=new Look();Point p=size();l.w=p.x;l.h=p.y;
  List<AccessibilityNodeInfo> roots=new ArrayList<>();
  try{
   for(AccessibilityWindowInfo w:getWindows()){
    int type=w.getType();
    if(type==AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY||type==AccessibilityWindowInfo.TYPE_INPUT_METHOD)continue;
    AccessibilityNodeInfo r=w.getRoot();
    if(r==null)continue;
    if(w.isActive()){l.pkg=String.valueOf(r.getPackageName());roots.add(0,r);}
    else if(type==AccessibilityWindowInfo.TYPE_APPLICATION||type==AccessibilityWindowInfo.TYPE_SYSTEM&&w.isFocused())roots.add(r);
   }
  }catch(RuntimeException ignored){}
  if(roots.isEmpty()){AccessibilityNodeInfo r=getRootInActiveWindow();if(r!=null){roots.add(r);l.pkg=String.valueOf(r.getPackageName());}}
  // Its own page has nothing to work on.
  if(l.pkg.equals(getPackageName())){l.app="Ibra Dive";l.own=true;return l;}
  int[] left={2500};
  for(AccessibilityNodeInfo r:roots)walk(r,l,left,null);
  try{l.app=String.valueOf(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(l.pkg,0)));}catch(Exception e){l.app=l.pkg;}
  if(picture)l.shot=shot(l);
  return l;
 }
 private static String text(CharSequence s){
  if(s==null)return "";
  String t=s.toString().replaceAll("\\s+"," ").trim();return t.length()>140?t.substring(0,139)+"…":t;
 }
 private static String inside(AccessibilityNodeInfo n,int depth){
  StringBuilder b=new StringBuilder();
  for(int i=0;i<n.getChildCount()&&b.length()<140;i++){
   AccessibilityNodeInfo c=n.getChild(i);
   if(c==null||!c.isVisibleToUser()||c.isClickable()&&depth>0)continue;
   String t=c.isPassword()?"":text(c.getText());if(t.isEmpty())t=text(c.getContentDescription());
   if(t.isEmpty()&&depth<4)t=inside(c,depth+1);
   if(!t.isEmpty()){if(b.length()>0)b.append(" · ");b.append(t);}
  }
  return text(b);
 }
 private void walk(AccessibilityNodeInfo n,Look l,int[] left,String above){
  if(n==null||left[0]--<=0||l.items.size()>=170||!n.isVisibleToUser())return;
  Rect b=new Rect();n.getBoundsInScreen(b);
  boolean seen=b.intersect(0,0,l.w,l.h)&&b.width()>2&&b.height()>2;
  String own=above;
  if(seen){
   boolean secret=n.isPassword(),field=n.isEditable(),tap=n.isClickable()||n.isCheckable();
   String t=secret?"":text(n.getText());if(t.isEmpty())t=text(n.getContentDescription());
   if(field&&Build.VERSION.SDK_INT>=26&&t.isEmpty())t=text(n.getHintText());
   if(tap&&t.isEmpty()&&!field)t=inside(n,0);
   String kind=field?"field":n.isCheckable()?"switch":tap?"button":n.isScrollable()?"list":"text";
   // A row already carries the words inside it.
   boolean said=kind.equals("text")&&above!=null&&!t.isEmpty()&&above.contains(t);
   if(!said&&(tap||field||!t.isEmpty()||n.isScrollable())){
    Item i=new Item();i.node=n;i.box=b;i.secret=secret;i.kind=kind;
    StringBuilder s=new StringBuilder(t);
    if(secret)s.append(" (password, only the owner types here)");
    if(n.isCheckable())s.append(n.isChecked()?" (on)":" (off)");
    if(n.isSelected())s.append(" (selected)");
    if(n.isFocused())s.append(" (focused)");
    if(!n.isEnabled())s.append(" (disabled)");
    i.label=s.toString();l.items.add(i);i.id=l.items.size();
   }
   if(tap&&!t.isEmpty())own=t;
  }
  for(int i=0;i<n.getChildCount();i++)walk(n.getChild(i),l,left,own);
 }
 /** What the model reads beside the picture. Positions are in its own units. */
 static String describe(Look l,double sx,double sy){
  StringBuilder b=new StringBuilder();
  for(Item i:l.items)b.append('[').append(i.id).append("] ").append(i.kind).append(" \"").append(i.label.replace('"','\'')).append("\" at ")
   .append(Math.round(i.box.centerX()*sx)).append(',').append(Math.round(i.box.centerY()*sy)).append('\n');
  return b.toString();
 }
 private Bitmap shot(final Look l){
  if(Build.VERSION.SDK_INT<30){Bitmap b=Capture.latest();return b;}
  for(int round=0;round<3;round++){
   long wait=shotAt+(Build.VERSION.SDK_INT>=34?340:1010)-SystemClock.uptimeMillis();
   if(wait>0)SystemClock.sleep(wait);
   shotAt=SystemClock.uptimeMillis();
   final Bitmap[] got=new Bitmap[1];final int[] bad={0};final CountDownLatch done=new CountDownLatch(1);
   try{
    takeScreenshot(Display.DEFAULT_DISPLAY,Runnable::run,new TakeScreenshotCallback(){
     public void onSuccess(ScreenshotResult r){
      try{
       HardwareBuffer(r,got);
      }finally{done.countDown();}
     }
     public void onFailure(int code){bad[0]=code;done.countDown();}
    });
    if(done.await(4,TimeUnit.SECONDS)&&got[0]!=null)return got[0];
   }catch(InterruptedException e){Thread.currentThread().interrupt();return null;}
   catch(RuntimeException e){return null;}
   if(bad[0]!=ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT){l.hidden=bad[0]!=0;return null;}
  }
  return null;
 }
 private static void HardwareBuffer(ScreenshotResult r,Bitmap[] got){
  android.hardware.HardwareBuffer h=r.getHardwareBuffer();
  Bitmap b=Bitmap.wrapHardwareBuffer(h,r.getColorSpace());
  if(b!=null)got[0]=b.copy(Bitmap.Config.ARGB_8888,false);
  h.close();
 }
 /** Waits until the page rests, so the next look shows the result. */
 void settle(long since,int least,int most,int slow){
  while(!Thread.currentThread().isInterrupted()){
   long now=SystemClock.uptimeMillis(),spent=now-since;
   if(spent>=most||spent>=least&&now-changedAt>=220&&(changedAt>=since||spent>=least+slow))return;
   SystemClock.sleep(25);
  }
 }
 String front(){AccessibilityNodeInfo r=getRootInActiveWindow();return r==null||r.getPackageName()==null?"":r.getPackageName().toString();}

 // MARK: Touching

 private boolean gesture(Path path,long ms){
  if(Build.VERSION.SDK_INT<24)return false;
  final boolean[] ok={false};final CountDownLatch done=new CountDownLatch(1);
  // The panel must not catch a touch meant for what is under it.
  if(panel!=null)panel.through(true);
  try{
   GestureDescription g=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,ms)).build();
   if(!dispatchGesture(g,new GestureResultCallback(){
    public void onCompleted(GestureDescription d){ok[0]=true;done.countDown();}
    public void onCancelled(GestureDescription d){done.countDown();}
   },main))return false;
   done.await(ms+2500,TimeUnit.MILLISECONDS);
  }catch(InterruptedException e){Thread.currentThread().interrupt();}
  catch(RuntimeException e){return false;}
  finally{if(panel!=null)panel.through(false);}
  return ok[0];
 }
 private static Path at(float x,float y){Path p=new Path();p.moveTo(x,y);p.lineTo(x+1,y);return p;}
 private static AccessibilityNodeInfo able(AccessibilityNodeInfo n,int action){
  for(int i=0;n!=null&&i<8;i++,n=n.getParent())if((action==AccessibilityNodeInfo.ACTION_LONG_CLICK?n.isLongClickable():n.isClickable())&&n.isEnabled())return n;
  return null;
 }
 private Item under(Look l,int x,int y){
  Item best=null;
  for(Item i:l.items)if(i.box.contains(x,y)&&able(i.node,AccessibilityNodeInfo.ACTION_CLICK)!=null&&(best==null||i.box.width()*(long)i.box.height()<best.box.width()*(long)best.box.height()))best=i;
  return best;
 }
 boolean tap(Look l,Item i,int x,int y){
  if(i==null&&Build.VERSION.SDK_INT<24)i=under(l,x,y);
  if(i!=null){
   AccessibilityNodeInfo n=able(i.node,AccessibilityNodeInfo.ACTION_CLICK);
   // A field needs the focus as well, or typing finds nothing.
   if(i.kind.equals("field"))i.node.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
   if(n!=null&&n.performAction(AccessibilityNodeInfo.ACTION_CLICK))return true;
   x=i.box.centerX();y=i.box.centerY();
  }
  return gesture(at(x,y),60);
 }
 boolean hold(Look l,Item i,int x,int y,long ms){
  if(i!=null){
   AccessibilityNodeInfo n=able(i.node,AccessibilityNodeInfo.ACTION_LONG_CLICK);
   if(n!=null&&n.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK))return true;
   x=i.box.centerX();y=i.box.centerY();
  }
  return gesture(at(x,y),ms);
 }
 boolean scroll(Look l,String way,String amount,int y){
  boolean ahead=way.equals("down")||way.equals("right"),side=way.equals("left")||way.equals("right");
  if(Build.VERSION.SDK_INT>=24){
   float far=amount.equals("little")?.12f:amount.equals("page")?.62f:.34f;
   float cx=l.w/2f,cy=y>0?y:l.h*.52f;
   float d=(side?l.w:l.h)*far/2*(ahead?1:-1);
   Path p=new Path();
   if(side){p.moveTo(clip(cx+d,l.w),cy);p.lineTo(clip(cx-d,l.w),cy);}
   else{p.moveTo(cx,clip(cy+d,l.h));p.lineTo(cx,clip(cy-d,l.h));}
   if(gesture(p,320))return true;
  }
  Item best=null;
  for(Item i:l.items)if(i.node.isScrollable()&&(best==null||i.box.width()*(long)i.box.height()>best.box.width()*(long)best.box.height()))best=i;
  return best!=null&&best.node.performAction(ahead?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
 }
 private static float clip(float v,int most){return Math.max(most*.06f,Math.min(most*.94f,v));}
 boolean drag(int x,int y,int u,int v){Path p=new Path();p.moveTo(x,y);p.lineTo(u,v);return gesture(p,650);}

 /** Null when it worked, or why not. */
 String type(String words,boolean fresh,boolean submit){
  AccessibilityNodeInfo n=findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
  if(n==null||!n.isEditable()){
   n=null;
   for(Item i:look(false).items)if(i.kind.equals("field")){if(n!=null){n=null;break;}n=i.node;}
   if(n==null)return "No text field is focused. Tap the field first.";
   n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
  }
  if(n.isPassword())return "That is a password field. Only the owner may type there. Tell them with reply.";
  if(!words.isEmpty()){
   String had=n.getText()==null?"":n.getText().toString();
   if(Build.VERSION.SDK_INT>=26&&n.isShowingHintText())had="";
   Bundle b=new Bundle();
   String all=fresh?words:had+words;
   b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,all);
   if(!n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b)){
    ClipboardManager c=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
    c.setPrimaryClip(ClipData.newPlainText("",words));
    if(!n.performAction(AccessibilityNodeInfo.ACTION_PASTE))return "This field takes no text from outside. Tap the keys on the screen instead.";
   }
  }
  if(submit){SystemClock.sleep(120);return enter()?null:"Typed, but there was no Return. Tap the search or send button.";}
  return null;
 }
 boolean enter(){
  AccessibilityNodeInfo n=findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
  return n!=null&&Build.VERSION.SDK_INT>=30&&n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
 }
 boolean erase(int times){
  AccessibilityNodeInfo n=findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
  if(n==null||n.isPassword()||n.getText()==null)return false;
  String had=n.getText().toString();Bundle b=new Bundle();
  b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,had.substring(0,Math.max(0,had.length()-times)));
  return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b);
 }
 /** Arrow keys for a TV. Before Android 13 the focus is moved by hand. */
 boolean arrow(String key){
  int at=Arrays.asList("up","down","left","right","ok").indexOf(key);
  if(at<0)return false;
  if(Build.VERSION.SDK_INT>=33&&performGlobalAction(16+at))return true;
  AccessibilityNodeInfo n=findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
  if(n==null)return false;
  if(at==4){AccessibilityNodeInfo c=able(n,AccessibilityNodeInfo.ACTION_CLICK);return c!=null&&c.performAction(AccessibilityNodeInfo.ACTION_CLICK);}
  AccessibilityNodeInfo next=n.focusSearch(new int[]{View.FOCUS_UP,View.FOCUS_DOWN,View.FOCUS_LEFT,View.FOCUS_RIGHT}[at]);
  return next!=null&&next.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
 }
}
