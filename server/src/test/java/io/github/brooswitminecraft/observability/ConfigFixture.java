package io.github.brooswitminecraft.observability;
import java.lang.reflect.*;
class ConfigFixture{
 public static void main(String[] args)throws Exception{
  var method=ObservabilityConfig.class.getDeclaredMethod("httpsOnly",String.class,String.class,boolean.class);method.setAccessible(true);
  String host="otel.observability.app.launchdarkly.com";
  if(!method.invoke(null,"https://"+host+":4318",host,true).equals("https://"+host+":4318"))throw new AssertionError("official endpoint");
  for(String invalid:new String[]{"http://"+host,"https://"+host+".example.net","https://"+host+"@example.net","https://"+host+":1234","https://"+host+"/private","https://"+host+"?key=bad","https://example.net"}){
   try{method.invoke(null,invalid,host,true);throw new AssertionError("not rejected");}catch(InvocationTargetException e){if(!(e.getCause() instanceof IllegalArgumentException))throw e;}
  }
  var s=new ObservabilityConfig.Settings(ObservabilityConfig.Mode.PERSONAL,"FAKE_SECRET_CANARY","not used","not used","WARN",1,100,10);
  if(s.toString().contains("FAKE_SECRET_CANARY"))throw new AssertionError("key disclosed");
  System.out.println("CONFIG_PASS exact official HTTPS host/port/path; arbitrary/userinfo/HTTP endpoints blocked; secret display redacted; no network");
 }
}
