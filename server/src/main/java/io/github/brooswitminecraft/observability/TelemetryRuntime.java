package io.github.brooswitminecraft.observability;

import com.launchdarkly.observability.*;
import com.launchdarkly.sdk.server.*;
import io.opentelemetry.api.*;
import io.opentelemetry.api.common.*;
import io.opentelemetry.api.logs.Severity;
import io.opentelemetry.api.trace.*;
import io.opentelemetry.instrumentation.runtimemetrics.java17.RuntimeMetrics;
import io.opentelemetry.instrumentation.log4j.appender.v2_17.OpenTelemetryAppender;
import org.apache.logging.log4j.LogManager;
import java.time.Duration;
import java.util.List;

/** Private localhost proof only. Uses the official SDK/plugin and runtime/log appender. */
public final class TelemetryRuntime implements AutoCloseable {
    private LDClient client;private RuntimeMetrics runtime;private OpenTelemetryAppender appender;
    public OpenTelemetry otel=OpenTelemetry.noop();
    public static final String LOGGER="sickos.observability.safe";

    TelemetryRuntime(ObservabilityConfig.Settings settings)throws Exception {
        String local="http://127.0.0.1:14318"; // base remains offline even in approved personal observability mode
        String dummy=settings.key();
        var options=new ObservabilityOptions.Builder().enabled(true).manualStart(true).shutdownHook(false)
            .serviceName("sickos").serviceVersion("0.1.0").environment(settings.mode()==ObservabilityConfig.Mode.LOCAL?"local":"personal")
            .otlpEndpoint(settings.otlp()).backendUrl(settings.sampling()).proxySelector(java.net.ProxySelector.of(null)).logsApiLevel(ObservabilityOptions.LogLevel.INFO).build();
        // No flag polling/stream/events/diagnostics; even disabled endpoints are explicitly local.
        var config=new LDConfig.Builder().offline(true).diagnosticOptOut(true).dataSource(Components.externalUpdatesOnly()).events(Components.noEvents())
            .serviceEndpoints(Components.serviceEndpoints().streaming(local).polling(local).events(local))
            .plugins(Components.plugins().setPlugins(List.of(new ObservabilityPlugin(options)))).startWait(Duration.ZERO).build();
        try {
        client=new LDClient(dummy,config);LDObserve.start(dummy,options);otel=LDObserve.getOpenTelemetry();

        runtime=RuntimeMetrics.builder(otel).disableFeature(io.opentelemetry.instrumentation.runtimemetrics.java17.JfrFeature.NETWORK_IO_METRICS).disableFeature(io.opentelemetry.instrumentation.runtimemetrics.java17.JfrFeature.LOCK_METRICS).disableFeature(io.opentelemetry.instrumentation.runtimemetrics.java17.JfrFeature.MEMORY_ALLOCATION_METRICS).build(); // official JVM metrics (CPU, heap, GC, threads)
        // Only our explicit safe structured diagnostic logger, not root/chat/raw player logs.
        appender=OpenTelemetryAppender.builder().setName("SickosSafeLocalOtel").setOpenTelemetry(otel).setCaptureContextDataAttributes("").setCaptureExperimentalAttributes(false).captureCodeAttributes(false).setCaptureMapMessageAttributes(false).setCaptureMarkerAttribute(false).build();appender.start();
        var context=(org.apache.logging.log4j.core.LoggerContext)LogManager.getContext(false);
        var configLogger=new org.apache.logging.log4j.core.config.LoggerConfig(LOGGER,safeLevel(settings.logLevel()),false);
        configLogger.addAppender(appender,null,null);context.getConfiguration().addLogger(LOGGER,configLogger);context.updateLoggers();
        }catch(Exception | LinkageError failure){try{close();}catch(Exception | LinkageError ignored){}throw failure;}
    }
    private static org.apache.logging.log4j.Level safeLevel(String level){return switch(level){case "ERROR"->org.apache.logging.log4j.Level.ERROR;case "OFF"->org.apache.logging.log4j.Level.OFF;default->org.apache.logging.log4j.Level.WARN;};}
    public void close()throws Exception {
        if(client==null)return;
        try{if(appender!=null){var context=(org.apache.logging.log4j.core.LoggerContext)LogManager.getContext(false);context.getConfiguration().removeLogger(LOGGER);context.updateLoggers();appender.stop();}}finally{try{if(runtime!=null)runtime.close();}finally{try{client.close();}finally{try{LDObserve.flush();}finally{LDObserve.shutdown();}}}}
    }
}
