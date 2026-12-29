package io.github.ibrata2.dive;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.view.*;
import android.widget.*;

/** What shows over other apps: the state of the call, a question, or the button that starts one. */
final class Panel {
 private final Hands h;private final WindowManager wm;private View shown;private Mark mark;private TextView words;private String made="";private WindowManager.LayoutParams at;
 Panel(Hands h){this.h=h;Store.open(h);wm=(WindowManager)h.getSystemService(Hands.WINDOW_SERVICE);}
 void close(){if(shown!=null)try{wm.removeView(shown);}catch(RuntimeException ignored){}shown=null;mark=null;words=null;made="";}
 void level(float v){if(mark!=null)mark.level(v);}
 /** Lets a gesture reach what is under it. */
 void through(boolean on){
  final java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
  new android.os.Handler(h.getMainLooper()).post(()->{
   if(shown!=null&&at!=null)try{
    at.flags=on?at.flags|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE:at.flags&~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;wm.updateViewLayout(shown,at);
   }catch(RuntimeException ignored){}
   done.countDown();
  });
  if(on)try{done.await(300,java.util.concurrent.TimeUnit.MILLISECONDS);android.os.SystemClock.sleep(30);}catch(InterruptedException e){Thread.currentThread().interrupt();}
 }
 private int dp(float v){return Ui.dp(h,v);}
 void refresh(){
  Call c=Call.now;
  String want=c!=null?(c.question!=null?"ask":"call"):Store.on("bubble",false)&&!Main.kind(h).equals("tv")?"bubble":"";
  if(Main.front)want="";
  if(!want.equals(made)||want.equals("ask")&&words!=null&&!words.getText().toString().equals(c.question)){close();made=want;if(!want.isEmpty())build(want,c);}
  if(c==null||words==null||mark==null)return;
  words.setText(line(c));mark.mood(c.stage==Agent.Stage.THINKING||c.stage==Agent.Stage.ACTING?2:1);
 }
 static String line(Call c){
  switch(c.stage){
   case HEARING:return c.heard.isEmpty()?Store.t("أسمعك","Hearing you"):c.heard;
   case THINKING:return Store.t("أفكر","Thinking");
   case LISTENING:return c.deaf?Store.t("اكتب الطلب من التطبيق","Type in the app"):Store.t("تكلّم","Listening");
   default:return c.words.isEmpty()?Store.t("تكلّم","Listening"):c.words;
  }
 }
 private void build(String kind,Call c){
  boolean ask=kind.equals("ask"),tv=Main.kind(h).equals("tv");
  LinearLayout v=new LinearLayout(h);v.setLayoutDirection(Store.arabic()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
  mark=null;words=null;
  int flags=WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
  // With a remote the two answers need the focus.
  if(!(ask&&tv))flags|=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
  at=new WindowManager.LayoutParams(-2,-2,Build.VERSION.SDK_INT>=22?WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE,flags,PixelFormat.TRANSLUCENT);
  if(kind.equals("bubble")){
   v.setBackground(Ui.shape(h,0xee0b0b0d,30));v.setElevation(dp(6));mark=new Mark(h,false);v.setPadding(dp(13),dp(13),dp(13),dp(13));v.addView(mark,dp(30),dp(30));
   v.setContentDescription(Store.t("ابدأ Ibra Dive","Start Ibra Dive"));
   at.gravity=Gravity.TOP|Gravity.LEFT;at.x=dp(6);at.y=h.getResources().getDisplayMetrics().heightPixels/3;
   v.setOnTouchListener(new View.OnTouchListener(){float x,y;int ox,oy;boolean moved;
    public boolean onTouch(View w,MotionEvent e){
     if(e.getAction()==MotionEvent.ACTION_DOWN){x=e.getRawX();y=e.getRawY();ox=at.x;oy=at.y;moved=false;}
     else if(e.getAction()==MotionEvent.ACTION_MOVE){
      if(Math.hypot(e.getRawX()-x,e.getRawY()-y)>dp(8))moved=true;
      if(moved){at.x=ox+(int)(e.getRawX()-x);at.y=oy+(int)(e.getRawY()-y);wm.updateViewLayout(shown,at);}
     }else if(e.getAction()==MotionEvent.ACTION_UP&&!moved)h.startActivity(new Intent(h,Start.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
     return true;
    }});
  }else if(ask){
   v.setOrientation(LinearLayout.VERTICAL);v.setBackground(Ui.shape(h,0xf717171b,24));v.setPadding(dp(20),dp(18),dp(20),dp(16));v.setElevation(dp(10));
   words=Ui.bold(Ui.text(h,c.question,18,Ui.INK));words.setMaxWidth(dp(420));v.addView(words);Ui.gap(v,14);
   LinearLayout row=new LinearLayout(h);TextView yes=Ui.button(h,Store.t("سماح","Allow"),0,()->{Call n=Call.now;if(n!=null)n.allow(true);}),no=Ui.button(h,Store.t("عدم السماح","Don’t allow"),1,()->{Call n=Call.now;if(n!=null)n.allow(false);});
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1),q=new LinearLayout.LayoutParams(0,-2,1);q.setMarginStart(dp(10));row.addView(yes,p);row.addView(no,q);v.addView(row,-1,-2);
   at.width=Math.min(h.getResources().getDisplayMetrics().widthPixels-dp(24),dp(460));at.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;at.y=dp(28);
   if(tv)no.requestFocus();
  }else{
   v.setGravity(Gravity.CENTER_VERTICAL);v.setBackground(Ui.shape(h,0xee0b0b0d,24));v.setPadding(dp(14),dp(7),dp(7),dp(7));v.setElevation(dp(6));
   mark=new Mark(h,false);v.addView(mark,dp(24),dp(24));
   words=Ui.text(h,"",15,Ui.INK);words.setMaxLines(2);words.setEllipsize(android.text.TextUtils.TruncateAt.END);words.setMaxWidth(Math.min(h.getResources().getDisplayMetrics().widthPixels*6/10,dp(380)));
   words.setPadding(dp(11),0,dp(11),0);v.addView(words);
   if(!tv){
    TextView x=Ui.bold(Ui.text(h,"✕",15,Ui.INK));x.setGravity(Gravity.CENTER);x.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);x.setBackground(Ui.touch(h,Ui.RED,18));x.setContentDescription(Store.t("إيقاف","Stop"));
    x.setOnClickListener(w->{Call n=Call.now;if(n!=null)n.end("");});v.addView(x,dp(36),dp(36));
   }
   at.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;at.y=dp(tv?20:30);
  }
  try{wm.addView(v,at);shown=v;}catch(RuntimeException e){shown=null;}
 }
}
