package io.github.brooswitminecraft.observability.client;

import io.github.brooswitminecraft.observability.ObservabilityApi;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import org.apache.logging.log4j.*;
import org.apache.logging.log4j.core.*;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

/** This class exists only in the physical-client artifact. No server SDK or server config. */
@Mod(value="sickosobservability",dist=Dist.CLIENT)
public final class ClientStart {
    private static final long PERIOD_NANOS=10_000_000_000L;
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue ENABLE,CONSENT;
    private static final ModConfigSpec.ConfigValue<String> COLLECTOR;
    static {
        var b=new ModConfigSpec.Builder();
        ENABLE=b.comment("Optional client gameplay performance observations, off by default.").define("enabled",false);
        CONSENT=b.comment("Explicitly agree to send anonymous aggregate frame/FPS and warning/error counts to your configured collector. No replay, text logs, player info or screenshots.").define("consent",false);
        COLLECTOR=b.comment("Owned HTTPS OTLP metrics URL, including /v1/metrics. Leave blank to disable. Runtime scoped collector token SICKOS_OBSERVABILITY_CLIENT_RELAY_TOKEN is required. Not a LaunchDarkly SDK key.").define("collectorUrl","");
        SPEC=b.build();
    }
    private volatile ClientMetrics metrics;
    private RelayTransport transport;
    private String publicId="";
    private long lastFlush, anchorMono, anchorEpoch;
    private boolean attempted;
    private AbstractAppender logCounter;
    public ClientStart(ModContainer container){
        container.registerConfig(ModConfig.Type.CLIENT,SPEC,"sickosobservability-client.toml");
        NeoForge.EVENT_BUS.addListener(this::clientTick);
        NeoForge.EVENT_BUS.addListener(this::frame);
        NeoForge.EVENT_BUS.addListener(this::shutdown);
    }
    private void frame(RenderFrameEvent.Post ignored){ClientMetrics m=metrics;if(m!=null)m.frame(System.nanoTime());}
    private long epochNanos(){return anchorEpoch+(System.nanoTime()-anchorMono);}
    private void clientTick(ClientTickEvent.Post ignored){
        if(!SPEC.isLoaded())return;
        if(!ENABLE.get()||!CONSENT.get()){if(metrics!=null)stop();attempted=false;return;}
        if(!attempted){attempted=true;start();}
        ClientMetrics m=metrics;if(m==null)return;
        long now=System.nanoTime();if(now-lastFlush>=PERIOD_NANOS){lastFlush=now;var w=m.drain(epochNanos());if(!w.points().isEmpty())transport.offer(OtlpMetrics.encode(w,publicId));}
    }
    private void start(){
        RelayTransport configured=ClientGate.open(ENABLE.get(),CONSENT.get(),COLLECTOR.get(),()->System.getenv("SICKOS_OBSERVABILITY_CLIENT_RELAY_TOKEN"));if(configured==null)return;
        // Optional public mobile key/client ID only; never read a server SDK key.
        String value=System.getenv("SICKOS_OBSERVABILITY_CLIENT_ID");
        if(value!=null&&!value.isBlank()&&!OtlpMetrics.isPublicId(value)){configured.close();return;}
        publicId=value==null?"":value;
        anchorMono=System.nanoTime();anchorEpoch=System.currentTimeMillis()*1_000_000L;
        ClientMetrics m=new ClientMetrics(anchorEpoch);transport=configured;metrics=m;lastFlush=anchorMono;
        ObservabilityApi.attach(m);
        try {
            logCounter=new AbstractAppender("SickosClientSeverityCounts",null,null,true,Property.EMPTY_ARRAY){
                @Override public void append(LogEvent event){
                    // Only severity and presence of an exception; never message, stack, MDC or context.
                    Level level=event.getLevel();boolean error=level.isMoreSpecificThan(Level.ERROR);boolean warn=!error&&level.isMoreSpecificThan(Level.WARN);
                    ClientMetrics active=metrics;if(active!=null&&(warn||error))active.log(warn,error,event.getThrown()!=null);
                }
            };
            logCounter.start();var context=(LoggerContext)LogManager.getContext(false);context.getConfiguration().getRootLogger().addAppender(logCounter,Level.WARN,null);context.updateLoggers();
        }catch(RuntimeException ignored){stop();} // fail open; no exported setup error
    }
    private void shutdown(GameShuttingDownEvent ignored){stop();}
    private void stop(){
        ClientMetrics m=metrics;metrics=null;
        if(m!=null){ObservabilityApi.detach();m.close();}
        if(logCounter!=null){try{var context=(LoggerContext)LogManager.getContext(false);context.getConfiguration().getRootLogger().removeAppender(logCounter.getName());context.updateLoggers();logCounter.stop();}catch(RuntimeException ignored){}logCounter=null;}
        if(transport!=null){transport.close();transport=null;}publicId=""; // no flush on opt-out, no retained data
    }
}
