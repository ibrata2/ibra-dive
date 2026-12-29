package io.github.ibrata2.dive;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;

/** The model that reads the screen and picks the steps, on the owner's own account. */
final class Brain {
 static final class Provider {
  final String id,name,base,page;final String[] models;final boolean hears;
  Provider(String id,String name,String base,String page,boolean hears,String... models){
   this.id=id;this.name=name;this.base=base;this.page=page;this.hears=hears;this.models=models;
  }
 }
 static final Provider[] ALL={
  new Provider("gemini","Google Gemini","https://generativelanguage.googleapis.com/v1beta/openai","https://aistudio.google.com/apikey",true,
   "gemini-3.8-flash","gemini-3.5-flash-lite","gemini-3.6-flash"),
  new Provider("openrouter","OpenRouter","https://openrouter.ai/api/v1","https://openrouter.ai/keys",false,
   "anthropic/claude-sonnet-5.6","anthropic/claude-haiku-5.5","openai/gpt-6.1-terra","anthropic/claude-opus-5.6"),
  new Provider("openai","OpenAI","https://api.openai.com/v1","https://platform.openai.com/api-keys",false,"gpt-6.1-terra"),
  new Provider("custom","","","",true)
 };
 /** What went wrong, in words for the owner. */
 static final class Fail extends Exception {
  final int status;
  Fail(int status,String words){super(words);this.status=status;}
 }
 static Provider provider(){
  String id=Store.get("brain","gemini");
  for(Provider p:ALL)if(p.id.equals(id))return p;
  return ALL[0];
 }
 static String base(){Provider p=provider();return p.id.equals("custom")?Store.get("custom.base","").replaceAll("/+$",""):p.base;}
 static String model(){Provider p=provider();return Store.get("model."+p.id,p.models.length>0?p.models[0]:"");}
 static String key(){return Store.secret(provider().id);}
 static boolean ready(){return provider().id.equals("custom")?!base().isEmpty()&&!model().isEmpty():!key().isEmpty();}
 /** These count in the picture's pixels. The others count in thousandths. */
 static boolean pixels(){String m=model().toLowerCase(Locale.ROOT);return m.contains("claude")||m.contains("gpt");}

 private static HttpURLConnection open(String path,String key,int wait) throws IOException {
  HttpURLConnection c=(HttpURLConnection)new URL(base()+path).openConnection();
  c.setConnectTimeout(12000);c.setReadTimeout(wait);
  if(!key.isEmpty())c.setRequestProperty("Authorization","Bearer "+key);
  c.setRequestProperty("X-Title","Ibra Dive");
  return c;
 }
 static String read(InputStream in) throws IOException {
  if(in==null)return "";
  ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[16384];int n;
  while((n=in.read(b))>0)out.write(b,0,n);
  in.close();return out.toString("UTF-8");
 }
 static volatile HttpURLConnection running;
 static void cancel(){final HttpURLConnection c=running;if(c!=null)new Thread(c::disconnect).start();}

 private static JSONObject post(String path,JSONObject body) throws Fail {
  HttpURLConnection c=null;
  try{
   c=open(path,key(),60000);running=c;
   c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
   byte[] raw=body.toString().getBytes("UTF-8");
   c.setFixedLengthStreamingMode(raw.length);
   OutputStream o=c.getOutputStream();o.write(raw);o.close();
   int code=c.getResponseCode();
   String text=read(code<400?c.getInputStream():c.getErrorStream());
   if(code!=200)throw explain(code,text);
   JSONObject r=new JSONObject(text);
   if(r.has("error"))throw explain(r.optJSONObject("error")==null?500:r.optJSONObject("error").optInt("code",500),text);
   return r;
  }catch(IOException e){throw new Fail(0,Store.t("ما وصلت للذكاء. افحص الإنترنت.","Couldn’t reach the AI. Check your internet."));}
  catch(JSONException e){throw new Fail(500,Store.t("رد الذكاء ما انفهم.","The AI’s answer wasn’t readable."));}
  finally{running=null;if(c!=null)c.disconnect();}
 }
 /** The service's own reason, without the key. */
 private static Fail explain(int code,String text){
  String why="";
  try{
   Object o=new JSONTokener(text).nextValue();if(o instanceof JSONArray)o=((JSONArray)o).opt(0);
   if(o instanceof JSONObject){Object e=((JSONObject)o).opt("error");why=e instanceof JSONObject?((JSONObject)e).optString("message"):e instanceof String?(String)e:"";}
  }catch(JSONException ignored){}
  if(!key().isEmpty())why=why.replace(key(),"…");
  why=why.replaceAll("\\s+"," ").trim();if(why.length()>260)why=why.substring(0,260)+"…";
  String w=why.toLowerCase(Locale.ROOT),who=provider().id.equals("custom")?model():provider().name;Fail f;
  if(w.contains("denied access"))f=new Fail(403,Store.t(who+" مانع هذا المشروع. سوي مفتاح بمشروع جديد، وإذا بقى سوي مفتاح بحساب كوكل ثاني.",who+" blocked this project. Make a key in a new project, or with another Google account."));
  else if(w.contains("leaked"))f=new Fail(403,Store.t("هذا المفتاح انكشف وكوكل وقفته. سوي مفتاح جديد.","This key was exposed, so it was turned off. Make a new one."));
  else if(w.contains("location is not supported"))f=new Fail(403,Store.t("كوكل ما تفتح الخدمة من مكان اتصالك الحالي. إذا مشغل VPN سده أو بدّل بلده.","Google doesn’t offer this where your connection is. If a VPN is on, turn it off or change its country."));
  else if(w.contains("api key")||w.contains("auth key")||w.contains("api_key"))f=new Fail(401,Store.t(who+" يكول المفتاح مو صحيح. انسخه كامل من جديد، أو سوي مفتاح جديد.",who+" says the key isn’t valid. Copy the whole key again, or make a new one."));
  else f=explain(code);
  return why.isEmpty()?f:new Fail(f.status,f.getMessage()+"\n\u200E"+why+" ("+code+")");
 }
 private static Fail explain(int code){
  String who=provider().id.equals("custom")?model():provider().name;
  switch(code){
   case 400:return new Fail(code,Store.t("الموديل رفض الطلب. جرّب موديل ثاني أو تأكد من المفتاح.","The model turned down the request. Try another model or check the key."));
   case 401:case 403:return new Fail(code,Store.t(who+" ما قبل المفتاح. وصّله من جديد.",who+" didn’t accept the key. Connect it again."));
   case 402:return new Fail(code,Store.t("خلص رصيدك في "+who+".","Your "+who+" credit has run out."));
   case 404:return new Fail(code,Store.t("هذا الموديل ما موجود. اختار غيره.","That model isn’t available. Pick another one."));
   case 429:return new Fail(code,Store.t("وصلت الحد المسموح حالياً. انتظر شوية أو بدّل الموديل.","You’ve reached the limit for now. Wait a little or switch the model."));
   default:return new Fail(code,Store.t(who+" بيه مشكلة هسه ("+code+").",who+" has a problem right now ("+code+")."));
  }
 }
 /** The model's message, whole, because some need their own fields back. */
 static JSONObject ask(JSONArray messages,JSONArray tools) throws Fail {
  for(int round=0;;round++)try{
   JSONObject body=new JSONObject().put("model",model()).put("messages",messages).put("tools",tools).put("tool_choice","auto");
   String p=provider().id,m=model();
   if(p.equals("gemini"))body.put("reasoning_effort","low");
   else if(p.equals("openai"))body.put("reasoning_effort","none");
   else if(p.equals("openrouter")){
    body.put("reasoning",m.contains("sonnet")||m.contains("opus")?new JSONObject().put("effort","low"):
     m.startsWith("openai/")?new JSONObject().put("effort","none"):new JSONObject().put("enabled",false));
    body.put("provider",new JSONObject().put("data_collection","deny"));
   }
   JSONArray choices=post("/chat/completions",body).optJSONArray("choices");
   JSONObject message=choices==null||choices.length()==0?null:choices.getJSONObject(0).optJSONObject("message");
   if(message==null)throw new Fail(500,Store.t("الذكاء ما رد.","The AI didn’t answer."));
   return message;
  }catch(JSONException e){throw new Fail(500,e.getClass().getSimpleName());}
  catch(Fail f){
   if(round>=2||!(f.status==0||f.status==429||f.status>=500)||Thread.currentThread().isInterrupted())throw f;
   try{Thread.sleep(f.status==429?2500:500);}catch(InterruptedException e){throw f;}
  }
 }
 /** Words in a recording, for devices without speech recognition of their own. */
 static String hear(byte[] wav) throws Fail {
  try{
   JSONArray parts=new JSONArray()
    .put(new JSONObject().put("type","text").put("text","Write down exactly what is said, in its own language"+(Store.arabic()?" (most likely Iraqi Arabic)":"")+". Only the words. If nobody clearly speaks, answer with a single dash."))
    .put(new JSONObject().put("type","input_audio").put("input_audio",new JSONObject().put("data",Base64.encodeToString(wav,Base64.NO_WRAP)).put("format","wav")));
   JSONObject body=new JSONObject().put("model",model()).put("messages",new JSONArray().put(new JSONObject().put("role","user").put("content",parts)));
   if(provider().id.equals("gemini"))body.put("reasoning_effort","low");
   String s=post("/chat/completions",body).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content","").trim();
   return s.equals("-")||s.equals("—")?"":s;
  }catch(JSONException e){throw new Fail(500,"JSON");}
 }
 static List<String> models() throws Fail {
  HttpURLConnection c=null;
  try{
   c=open("/models",key(),15000);
   int code=c.getResponseCode();
   if(code!=200)throw explain(code,read(c.getErrorStream()));
   JSONArray all=new JSONObject(read(c.getInputStream())).getJSONArray("data");
   List<String> names=new ArrayList<>();
   for(int i=0;i<all.length();i++)names.add(all.getJSONObject(i).getString("id").replaceFirst("^models/",""));
   Collections.sort(names);return names;
  }catch(IOException|JSONException e){throw new Fail(0,Store.t("ما وصلت للخدمة. افحص الإنترنت أو العنوان.","Couldn’t reach the service. Check the internet or the address."));}
  finally{if(c!=null)c.disconnect();}
 }
 // Sign in with OpenRouter. The owner approves it on their page, and the app gets a key, never a password.
 static final String BACK="ibradive://openrouter";
 static String loginPage(){
  byte[] raw=new byte[48];new java.security.SecureRandom().nextBytes(raw);
  String v=Base64.encodeToString(raw,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);
  Store.put("login",v);
  try{
   String h=Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(v.getBytes("UTF-8")),Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);
   return "https://openrouter.ai/auth?callback_url="+URLEncoder.encode(BACK,"UTF-8")+"&code_challenge="+h+"&code_challenge_method=S256";
  }catch(Exception e){throw new IllegalStateException(e);}
 }
 static boolean finishLogin(String code){
  String v=Store.get("login","");Store.put("login","");
  if(v.isEmpty()||code==null)return false;
  HttpURLConnection c=null;
  try{
   c=(HttpURLConnection)new URL("https://openrouter.ai/api/v1/auth/keys").openConnection();
   c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
   c.getOutputStream().write(new JSONObject().put("code",code).put("code_verifier",v).put("code_challenge_method","S256").toString().getBytes("UTF-8"));
   if(c.getResponseCode()!=200)return false;
   String key=new JSONObject(read(c.getInputStream())).getString("key");
   Store.secret("openrouter",key);Store.put("brain","openrouter");return true;
  }catch(Exception e){return false;}
  finally{if(c!=null)c.disconnect();}
 }
}
