package io.github.brooswitminecraft.observability;
import net.neoforged.neoforge.common.ModConfigSpec;
import java.net.URI;
import java.util.UUID;

final class ObservabilityConfig{
    enum Mode{OFF,LOCAL,PERSONAL}
    static final ModConfigSpec SPEC;
    private static final ModConfigSpec.EnumValue<Mode> MODE;
    private static final ModConfigSpec.IntValue PORT,WINDOW,SLOW_MS,SLOW_INTERVAL;
    private static final ModConfigSpec.ConfigValue<String> LOG_LEVEL;
    static{
        var b=new ModConfigSpec.Builder();
        MODE=b.comment("OFF by default. LOCAL sends only to local collector. PERSONAL requires separate explicit runtime approval, key and HTTPS endpoints. Restart required.").defineEnum("mode",Mode.OFF);
        PORT=b.defineInRange("localPort",14318,1024,65535);
        WINDOW=b.defineInRange("domainWindowSeconds",1,1,60);
        SLOW_MS=b.defineInRange("slowTickMs",100,100,60000);
        SLOW_INTERVAL=b.defineInRange("slowTraceIntervalSeconds",10,10,600);
        LOG_LEVEL=b.define("safeLogLevel","WARN",x->x instanceof String s&&java.util.Set.of("WARN","ERROR","OFF").contains(s));
        SPEC=b.build();
    }
    record Settings(Mode mode,String key,String otlp,String sampling,String logLevel,int window,int slowMs,int slowInterval){@Override public String toString(){return "Settings[mode="+mode+", key=REDACTED]";}}
    static Settings settings(){
        String env=System.getenv("SICKOS_OBSERVABILITY_MODE");
        Mode mode=env==null?MODE.get():Mode.valueOf(env);
        if(mode==Mode.OFF)return null;
        String local="http://127.0.0.1:"+PORT.get();
        if(mode==Mode.LOCAL)return new Settings(mode,UUID.randomUUID().toString(),local,local+"/sampling",LOG_LEVEL.get(),WINDOW.get(),SLOW_MS.get(),SLOW_INTERVAL.get());
        // No defaults or embedded secrets; cannot silently send to a remote service.
        if(!"1".equals(System.getenv("SICKOS_OBSERVABILITY_PERSONAL_EXPORT_APPROVED")))throw new IllegalArgumentException("external export is not enabled");
        String key=System.getenv("SICKOS_OBSERVABILITY_SDK_KEY");
        if(key==null||key.isBlank())throw new IllegalArgumentException("missing runtime SDK key");
        String otlp=httpsOnly(System.getenv("SICKOS_OBSERVABILITY_OTLP_ENDPOINT"),"otel.observability.app.launchdarkly.com",true), sampling=httpsOnly(System.getenv("SICKOS_OBSERVABILITY_SAMPLING_ENDPOINT"),"pub.observability.app.launchdarkly.com",false);
        return new Settings(mode,key,otlp,sampling,LOG_LEVEL.get(),WINDOW.get(),SLOW_MS.get(),SLOW_INTERVAL.get());
    }
    private static String httpsOnly(String s,String expectedHost,boolean otlp){
        if(s==null)throw new IllegalArgumentException("missing explicit endpoint");
        URI uri=URI.create(s);if(!"https".equals(uri.getScheme())||!expectedHost.equalsIgnoreCase(uri.getHost())||uri.getUserInfo()!=null||uri.getFragment()!=null||uri.getQuery()!=null||!(uri.getPath().isEmpty()||"/".equals(uri.getPath()))||!(uri.getPort()==-1||uri.getPort()==443||(otlp&&uri.getPort()==4318)))throw new IllegalArgumentException("HTTPS endpoint required");
        return s;
    }
}
