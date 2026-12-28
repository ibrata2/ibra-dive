package io.github.ibrata2.dive;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** Black, chrome and one red, after the icon. */
final class Ui {
 static final int GROUND=0xff0b0b0d,SURFACE=0xff17171b,SOFT=0xff232329,LINE=0xff2c2c33,INK=0xfff4f4f6,DETAIL=0xffa3a3ad,RED=0xffe31414,GOOD=0xff3ecf8e,WARN=0xffffc24d;
 static float big=1;
 static int dp(Context c,float v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
 static GradientDrawable shape(Context c,int color,float r){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(c,r));return g;}
 /** Pressed, and a clear ring for a remote. */
 static Drawable touch(Context c,int color,float r){
  GradientDrawable f=shape(c,color,r),p=shape(c,Color.alpha(color)==0?0x22ffffff:mix(color),r);f.setStroke(dp(c,3),INK);
  StateListDrawable s=new StateListDrawable();s.addState(new int[]{android.R.attr.state_pressed},p);s.addState(new int[]{android.R.attr.state_focused},f);s.addState(new int[]{},shape(c,color,r));
  s.setExitFadeDuration(160);return s;
 }
 private static int mix(int c){return Color.rgb((Color.red(c)*4+255)/5,(Color.green(c)*4+255)/5,(Color.blue(c)*4+255)/5);}
 static TextView text(Context c,CharSequence s,float size,int color){
  TextView v=new TextView(c);v.setText(s);v.setTextSize(size*big);v.setTextColor(color);v.setLineSpacing(0,1.18f);
  v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);return v;
 }
 static TextView bold(TextView v){v.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));return v;}
 /** tone: 0 main, 1 quiet, 2 only words. */
 static TextView button(Context c,String s,int tone,Runnable go){
  TextView v=bold(text(c,s,17,tone==2?DETAIL:INK));v.setGravity(Gravity.CENTER);v.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
  v.setMinHeight(dp(c,(tone==2?46:58)*big));v.setPadding(dp(c,20),dp(c,10),dp(c,20),dp(c,10));
  v.setBackground(touch(c,tone==0?RED:tone==1?SOFT:0,29*big));plain(v);v.setFocusable(true);v.setClickable(true);v.setOnClickListener(x->go.run());
  return v;
 }
 /** Android 8 lays a grey sheet over whatever has the focus. The ring says it better. */
 static void plain(View v){if(android.os.Build.VERSION.SDK_INT>=26)v.setDefaultFocusHighlightEnabled(false);}
 static LinearLayout column(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
 static void gap(LinearLayout l,float v){l.addView(new View(l.getContext()),new LinearLayout.LayoutParams(1,dp(l.getContext(),v)));}
 /** A group of rows on one sheet. */
 static LinearLayout group(LinearLayout into,String title){
  Context c=into.getContext();
  if(title!=null){TextView t=bold(text(c,title,14,DETAIL));t.setPadding(dp(c,6),dp(c,22),dp(c,6),dp(c,8));into.addView(t);}else gap(into,14);
  LinearLayout g=column(c);g.setBackground(shape(c,SURFACE,20));g.setClipToOutline(true);into.addView(g,-1,-2);return g;
 }
 static View row(LinearLayout g,String title,String note,String value,Runnable go){
  Context c=g.getContext();
  if(g.getChildCount()>0){View d=new View(c);d.setBackgroundColor(LINE);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,1);p.setMarginStart(dp(c,18));g.addView(d,p);}
  LinearLayout r=new LinearLayout(c);r.setGravity(Gravity.CENTER_VERTICAL);r.setMinimumHeight(dp(c,60*big));r.setPadding(dp(c,18),dp(c,11),dp(c,18),dp(c,11));
  LinearLayout t=column(c);t.addView(text(c,title,17,INK));if(note!=null)t.addView(text(c,note,14,DETAIL));
  r.addView(t,new LinearLayout.LayoutParams(0,-2,1));
  if(value!=null){TextView v=text(c,value,15,DETAIL);v.setPaddingRelative(dp(c,12),0,0,0);v.setMaxWidth(dp(c,170));r.addView(v);v.setTag("value");}
  if(go!=null){plain(r);r.setBackground(touch(c,0,20));r.setFocusable(true);r.setClickable(true);r.setOnClickListener(x->go.run());}
  g.addView(r,-1,-2);return r;
 }
 static void toggle(LinearLayout g,String title,String note,String key,boolean usual,Runnable then){
  Context c=g.getContext();LinearLayout r=(LinearLayout)row(g,title,note,null,null);
  Switch s=new Switch(c);s.setChecked(Store.on(key,usual));s.setClickable(false);s.setFocusable(false);
  s.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{INK,DETAIL}));
  s.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{RED,0xff55555f}));
  r.addView(s);plain(r);r.setBackground(touch(c,0,20));r.setFocusable(true);r.setClickable(true);
  r.setOnClickListener(x->{boolean v=!s.isChecked();s.setChecked(v);Store.put(key,v);if(then!=null)then.run();});
 }
}
