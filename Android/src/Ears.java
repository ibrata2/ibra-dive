package io.github.ibrata2.dive;
import android.content.*;
import android.media.*;
import android.os.*;
import android.speech.*;
import java.io.*;
import java.util.*;

/** Listens for a whole call. Uses the device's own recognition, or the model on devices without one. */
final class Ears implements RecognitionListener {
 interface Heard {void part(String words);void whole(String words);void level(float v);void trouble(String words,boolean over);}
 private final Context c;private final Heard out;private final Handler main=new Handler(Looper.getMainLooper());
 private SpeechRecognizer own;private boolean open,quiet,exact=true;private int failures;
 private volatile Thread recorder;
 Ears(Context c,Heard out){this.c=c;this.out=out;}
 static boolean has(Context c){return SpeechRecognizer.isRecognitionAvailable(c);}
 static boolean byModel(Context c){return Store.get("ears","auto").equals("ai")||!has(c);}

 void open(){
  open=true;
  if(byModel(c)){
   if(!Brain.provider().hears||!Brain.ready()){out.trouble(Store.t("جهازك ما بيه خدمة صوت من كوكل. اختار Gemini حتى يسمعك، أو اكتب الطلب.","This device has no speech service. Choose Gemini so it can hear you, or type."),true);return;}
   record();
  }else start();
 }
 void close(){
  open=false;main.removeCallbacksAndMessages(null);
  if(own!=null){own.destroy();own=null;}
  Thread t=recorder;recorder=null;if(t!=null)t.interrupt();
  hush(false);
 }
 /** Its own voice shouldn't count as the owner's. */
 void pause(boolean p){
  if(quiet==p)return;
  quiet=p;
  if(own!=null){if(p)own.cancel();else again(120);}
 }
 private boolean hushed;
 /** The recognizer beeps on every start. Only muted when nothing is playing. */
 private void hush(boolean on){
  AudioManager a=(AudioManager)c.getSystemService(Context.AUDIO_SERVICE);
  if(Build.VERSION.SDK_INT<23||on==hushed||on&&a.isMusicActive())return;
  try{a.adjustStreamVolume(AudioManager.STREAM_MUSIC,on?AudioManager.ADJUST_MUTE:AudioManager.ADJUST_UNMUTE,0);hushed=on;}catch(RuntimeException ignored){}
 }
 private void again(long wait){main.removeCallbacks(starter);main.postDelayed(starter,wait);}
 private final Runnable starter=this::start;
 private void start(){
  if(!open||quiet)return;
  if(own==null){own=SpeechRecognizer.createSpeechRecognizer(c);own.setRecognitionListener(this);}
  String l=Store.arabic()?(exact?"ar-IQ":"ar"):"en-US";
  Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE,l).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
   .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE,c.getPackageName()).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
  hush(true);
  try{own.startListening(i);}catch(RuntimeException e){hush(false);out.trouble(Store.t("خدمة الصوت ما اشتغلت.","Speech recognition didn’t start."),true);return;}
  main.postDelayed(()->hush(false),650);
 }
 public void onReadyForSpeech(Bundle b){}
 public void onBeginningOfSpeech(){}
 public void onRmsChanged(float v){out.level(Math.max(0,Math.min(1,(v+2)/12)));}
 public void onBufferReceived(byte[] b){}
 public void onEndOfSpeech(){out.level(0);}
 public void onEvent(int t,Bundle b){}
 private static String words(Bundle b){ArrayList<String> w=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);return w==null||w.isEmpty()||w.get(0)==null?"":w.get(0).trim();}
 public void onPartialResults(Bundle b){String w=words(b);if(!w.isEmpty()&&!quiet)out.part(w);}
 public void onResults(Bundle b){failures=0;String w=words(b);if(!w.isEmpty()&&!quiet)out.whole(w);again(80);}
 public void onError(int code){
  out.level(0);
  if(!open)return;
  if(code==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS){out.trouble(Store.t("المايك مو مسموح. فعّله من إعدادات التطبيق.","The microphone isn’t allowed. Turn it on in the app’s settings."),true);return;}
  if(code==12||code==13){if(exact){exact=false;again(100);}else out.trouble(Store.t("خدمة الصوت ما تدعم هاي اللغة.","The speech service doesn’t support this language."),true);return;}
  if(code==SpeechRecognizer.ERROR_NO_MATCH||code==SpeechRecognizer.ERROR_SPEECH_TIMEOUT){again(120);return;}
  if(quiet)return;
  failures++;
  if(own!=null){own.destroy();own=null;}
  if(failures==4)out.trouble(Store.t("ما كاعد أسمعك زين. افحص الإنترنت.","I’m having trouble hearing you. Check the internet."),false);
  if(failures>9){out.trouble(Store.t("خدمة الصوت توقفت.","Speech recognition stopped."),true);return;}
  again(250L*failures);
 }

 // MARK: Without a service on the device

 private void record(){
  recorder=new Thread(()->{
   int rate=16000,size=Math.max(AudioRecord.getMinBufferSize(rate,16,2),6400);
   AudioRecord r=null;
   try{
    r=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,size);
    r.startRecording();
    short[] b=new short[800];double floor=300;int loud=0,still=0;boolean talking=false;
    ArrayDeque<short[]> before=new ArrayDeque<>();ByteArrayOutputStream said=new ByteArrayOutputStream();
    while(open&&recorder==Thread.currentThread()){
     int n=r.read(b,0,b.length);
     if(n<=0)throw new IllegalStateException();
     if(quiet){talking=false;said.reset();before.clear();loud=0;continue;}
     double sum=0;for(int i=0;i<n;i++)sum+=b[i]*(double)b[i];
     double power=Math.sqrt(sum/n);boolean voice=power>Math.max(420,floor*2.6);
     if(!voice)floor=floor*.96+power*.04;
     final float v=(float)Math.min(1,power/6000);main.post(()->out.level(v));
     short[] piece=Arrays.copyOf(b,n);
     if(!talking){
      before.add(piece);if(before.size()>8)before.poll();
      loud=voice?loud+1:0;
      if(loud>=3){talking=true;still=0;for(short[] p:before)add(said,p);before.clear();main.post(()->{if(open)out.part("…");});}
     }else{
      add(said,piece);still=voice?0:still+1;
      if(still>=17||said.size()>rate*2*20){
       talking=false;loud=0;final byte[] wav=wav(said.toByteArray(),rate);said.reset();
       if(wav.length>rate/2)new Thread(()->{
        try{final String w=Brain.hear(wav);main.post(()->{if(open&&!quiet)out.whole(w);});}
        catch(Brain.Fail f){main.post(()->{if(open)out.trouble(f.getMessage(),f.status==401||f.status==403);});}
       }).start();
      }
     }
    }
   }catch(RuntimeException e){main.post(()->{if(open)out.trouble(Store.t("ما كدرت أفتح المايك.","Couldn’t open the microphone."),true);});}
   finally{if(r!=null)try{r.release();}catch(RuntimeException ignored){}}
  },"ears");recorder.start();
 }
 private static void add(ByteArrayOutputStream o,short[] p){for(short s:p){o.write(s);o.write(s>>8);}}
 static byte[] wav(byte[] pcm,int rate){
  java.nio.ByteBuffer b=java.nio.ByteBuffer.allocate(44+pcm.length).order(java.nio.ByteOrder.LITTLE_ENDIAN);
  b.put("RIFF".getBytes()).putInt(36+pcm.length).put("WAVEfmt ".getBytes()).putInt(16).putShort((short)1).putShort((short)1).putInt(rate).putInt(rate*2)
   .putShort((short)2).putShort((short)16).put("data".getBytes()).putInt(pcm.length).put(pcm);
  return b.array();
 }
}
