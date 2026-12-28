package io.github.ibrata2.dive;
import android.content.*;
import android.os.Build;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** The owner's choices. Keys are encrypted with the device's own key store. */
final class Store {
 private static SharedPreferences prefs;
 static Context app;
 static void open(Context c){
  if(prefs!=null)return;
  app=c.getApplicationContext();
  prefs=app.getSharedPreferences("dive",Context.MODE_PRIVATE);
 }
 static String get(String k,String d){return prefs.getString(k,d);}
 static boolean on(String k,boolean d){return prefs.getBoolean(k,d);}
 static void put(String k,String v){prefs.edit().putString(k,v).apply();}
 static void put(String k,boolean v){prefs.edit().putBoolean(k,v).apply();}
 static boolean arabic(){
  String l=get("lang","");
  return l.isEmpty()?!java.util.Locale.getDefault().getLanguage().equals("en"):l.equals("ar");
 }
 /** Every text on screen, in the owner's language. */
 static String t(String ar,String en){return arabic()?ar:en;}

 private static SecretKey vault() throws Exception {
  KeyStore s=KeyStore.getInstance("AndroidKeyStore");s.load(null);
  if(s.containsAlias("dive"))return (SecretKey)s.getKey("dive",null);
  KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
  g.init(new KeyGenParameterSpec.Builder("dive",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
   .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
  return g.generateKey();
 }
 static void secret(String name,String value){
  if(value.isEmpty()){prefs.edit().remove("s."+name).apply();return;}
  String kept="p:"+value;
  if(Build.VERSION.SDK_INT>=23)try{
   Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,vault());
   kept="e:"+Base64.encodeToString(c.getIV(),2)+":"+Base64.encodeToString(c.doFinal(value.getBytes("UTF-8")),2);
  }catch(Exception ignored){}
  prefs.edit().putString("s."+name,kept).apply();
 }
 static String secret(String name){
  String kept=prefs.getString("s."+name,"");
  if(kept.startsWith("p:"))return kept.substring(2);
  if(kept.startsWith("e:"))try{
   String[] p=kept.split(":");
   Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
   c.init(Cipher.DECRYPT_MODE,vault(),new GCMParameterSpec(128,Base64.decode(p[1],2)));
   return new String(c.doFinal(Base64.decode(p[2],2)),"UTF-8");
  }catch(Exception ignored){}
  return "";
 }
}
