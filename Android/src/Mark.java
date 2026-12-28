package io.github.ibrata2.dive;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** The app's own sign: a chrome D and three red bars. During a call the bars are the owner's voice. */
final class Mark extends View {
 private final boolean whole;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private float now,want;private int mood;private boolean live;
 Mark(Context c,boolean whole){super(c);this.whole=whole;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
 /** 0 rests, 1 listens, 2 works. */
 void mood(int m){mood=m;live=m>0;invalidate();}
 void level(float v){want=v;}
 protected void onDraw(Canvas c){
  float s=Math.min(getWidth(),getHeight()),ox=(getWidth()-s)/2,oy=(getHeight()-s)/2;
  now+=(want-now)*.3f;double t=android.os.SystemClock.uptimeMillis()/1000.0;
  float[] mid=whole?new float[]{.2f,.293f,.386f}:new float[]{.24f,.5f,.76f},base=whole?new float[]{.28f,.5f,.28f}:new float[]{.36f,.74f,.36f};
  float bw=s*(whole?.074f:.17f);float[] tall=new float[3];
  for(int i=0;i<3;i++){
   float h=base[i];
   if(live)h=mood==2?base[i]*(float)(.75+.3*Math.sin(t*7+i*1.6)):base[i]*(.62f+.06f*(float)Math.sin(t*2+i))+now*(i==1?.34f:.42f);
   tall[i]=Math.min(h,whole?.8f:.98f)*s;
  }
  if(whole){
   // The shape follows the icon: a straight cut on the left, a full bow on the right.
   float w=s*.142f,l=ox+s*.18f,r=ox+s*.79f,top=oy+s*.211f,bot=oy+s*.789f;
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w);p.setStrokeCap(Paint.Cap.BUTT);
   p.setShader(new LinearGradient(l,top,r,bot,new int[]{0xff8b8d93,0xfff6f7f9,0xff6d6f76,0xffe9eaee,0xff56585f},new float[]{0,.28f,.5f,.72f,1},Shader.TileMode.CLAMP));
   Path d=new Path();d.moveTo(l,top);d.lineTo(ox+s*.5f,top);d.arcTo(new RectF(ox+s*.211f,top,r,bot),-90,180);d.lineTo(l,bot);c.drawPath(d,p);
   // The middle bar stands clear of the metal.
   p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(Ui.GROUND);float g=s*.022f,x=ox+s*mid[1],y=oy+s/2,k=bw/2+g;
   c.drawRoundRect(new RectF(x-k,y-tall[1]/2-g,x+k,y+tall[1]/2+g),k,k,p);
  }
  p.setStyle(Paint.Style.FILL);
  for(int i=0;i<3;i++){
   float h=tall[i],x=ox+s*mid[i],y=oy+s/2;
   p.setShader(new LinearGradient(x-bw/2,0,x+bw/2,0,new int[]{0xffff4a42,0xffee1111,0xffb00808},null,Shader.TileMode.CLAMP));
   c.drawRoundRect(new RectF(x-bw/2,y-h/2,x+bw/2,y+h/2),bw/2,bw/2,p);
  }
  p.setShader(null);
  if(live&&isShown())postInvalidateDelayed(33);
 }
}
