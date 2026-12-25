package io.github.brooswitminecraft.observability;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.minecraft.server.MinecraftServer;
import io.opentelemetry.api.metrics.*;
import java.time.Instant;
import org.apache.logging.log4j.LogManager;

@Mod(value="sickosobservability",dist=net.neoforged.api.distmarker.Dist.DEDICATED_SERVER)
public final class DedicatedServerObservability {
    private static TelemetryRuntime runtime;
    private static ObservabilityConfig.Settings settings;
        private static boolean attempted;
    private volatile boolean activeServer;
    private DoubleHistogram nativeMs,inclusiveMs,tps,targetTps,chunks;
    private LongCounter ticks,newChunks;
    private long pre,window,count,lastSlow;
    private Instant started;
    public DedicatedServerObservability(ModContainer container){
        container.registerConfig(ModConfig.Type.COMMON,ObservabilityConfig.SPEC,"sickosobservability-server.toml");
        NeoForge.EVENT_BUS.addListener(this::start);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,this::pre);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::post);
        NeoForge.EVENT_BUS.addListener(this::chunk);
        NeoForge.EVENT_BUS.addListener(this::stop);
        NeoForge.EVENT_BUS.addListener(this::shutdown);
    }
    static synchronized TelemetryRuntime acquire(){
        if(attempted)return runtime;
        attempted=true;
        try{
            settings=ObservabilityConfig.settings();if(settings==null)return null;
            runtime=new TelemetryRuntime(settings);
            var meter=runtime.otel.getMeter("sickos.optional-mods");
            ObservabilityApi.attach((name,unit,counter)->{if(counter){var c=meter.counterBuilder(name).setUnit(unit).ofDoubles().build();return c::add;}var h=meter.histogramBuilder(name).setUnit(unit).build();return h::record;});
            LogManager.getLogger(TelemetryRuntime.LOGGER).warn("observability enabled");
        }catch(Exception | LinkageError ex){
            // Never print exception text containing any endpoint/credential.
            LogManager.getLogger(DedicatedServerObservability.class).warn("Observability disabled: startup failed ({})",ex.getClass().getSimpleName());
            close();
        }
        return runtime;
    }
    private void start(ServerStartedEvent e){
        var r=acquire();if(r==null)return;
        Meter m=r.otel.getMeter("sickos.minecraft");
        nativeMs=m.histogramBuilder("minecraft.server.tick.native.duration").setUnit("ms").build();
        inclusiveMs=m.histogramBuilder("minecraft.server.tick.inclusive.duration").setUnit("ms").build();
        tps=m.histogramBuilder("minecraft.server.tps.observed").setUnit("tps").build();
        targetTps=m.histogramBuilder("minecraft.server.tps.target").setUnit("tps").build();
        chunks=m.histogramBuilder("minecraft.server.chunks.loaded").setUnit("{chunk}").build();
        ticks=m.counterBuilder("minecraft.server.ticks.completed").build();
        newChunks=m.counterBuilder("minecraft.server.chunks.generated").build();
        window=System.nanoTime();pre=count=lastSlow=0;activeServer=true;
    }
    private void pre(ServerTickEvent.Pre e){if(!activeServer)return;pre=System.nanoTime();started=Instant.now();}
    private void post(ServerTickEvent.Post e){
        if(!activeServer||pre==0)return;
        long now=System.nanoTime();double elapsed=(now-pre)/1e6;MinecraftServer s=e.getServer();
        long[] ring=s.getTickTimesNanos();double n=ring[Math.floorMod(s.getTickCount(),ring.length)]/1e6;
        nativeMs.record(n);inclusiveMs.record(elapsed);ticks.add(1);count++;
        if(now-window>=settings.window()*1_000_000_000L){
            tps.record(count*1e9/(now-window));targetTps.record(s.tickRateManager().tickrate());
            long k=0;for(var l:s.getAllLevels())k+=l.getChunkSource().getLoadedChunksCount();chunks.record(k);count=0;window=now;
        }
        if(elapsed>=settings.slowMs()&&now-lastSlow>settings.slowInterval()*1_000_000_000L){
            lastSlow=now;var span=runtime.otel.getTracer("sickos.minecraft").spanBuilder("minecraft.server.tick.slow")
              .setStartTimestamp(started).setAttribute("tick.native.ms",n).setAttribute("tick.inclusive.ms",elapsed).startSpan();
            try(var scope=span.makeCurrent()){LogManager.getLogger(TelemetryRuntime.LOGGER).warn("slow server tick; inclusive={}ms native={}ms",elapsed,n);}finally{span.end(started.plusNanos(now-pre));}
        }
        pre=0;
    }
    private void chunk(ChunkEvent.Load e){if(activeServer&&!e.getLevel().isClientSide()&&e.isNewChunk())newChunks.add(1);}
    private void stop(ServerStoppingEvent e){activeServer=false;close();}
    private void shutdown(GameShuttingDownEvent e){close();}
    static synchronized void close(){
        ObservabilityApi.detach();var old=runtime;runtime=null;if(old==null)return;
        Thread t=new Thread(()->{try{old.close();}catch(Exception|LinkageError ex){LogManager.getLogger(DedicatedServerObservability.class).warn("Telemetry shutdown failed ({})",ex.getClass().getSimpleName());}},"sickos-observability-close");
        t.setDaemon(true);t.start();try{t.join(3000);}catch(InterruptedException ex){Thread.currentThread().interrupt();}
    }
}
