package io.github.brooswitminecraft.observability.client;

import io.github.brooswitminecraft.observability.ObservabilityApi;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.nio.file.*;

public final class ClientProof {
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        AtomicInteger reads=new AtomicInteger();
        require(ClientGate.open(false,true,"https://dummy.invalid/v1/metrics",()->{reads.incrementAndGet();return "dummy";})==null,"disabled");
        require(ClientGate.open(true,false,"https://dummy.invalid/v1/metrics",()->{reads.incrementAndGet();return "dummy";})==null,"no consent");
        require(reads.get()==0,"disabled must not read token or initialize transport");
        require(ClientGate.open(true,true,"https://otel.observability.app.launchdarkly.com/v1/metrics",()->"dummy-collector-token")==null,"direct vendor endpoint forbidden");
        require(ClientGate.open(true,true,"http://127.0.0.1:12345/v1/metrics",()->"dummy-collector-token")==null,"production HTTP forbidden");
        require(ClientGate.open(true,true,"https://owned.invalid/v1/metrics",()->"sdk-secret-not-allowed")==null,"server SDK key forbidden");
        require(!OtlpMetrics.isPublicId("sdk-super-secret")&&OtlpMetrics.isPublicId("0123456789abcdef01234567")&&OtlpMetrics.isPublicId("mob-0123456789abcdef"),"public credential classification");
        long start=100000000000L; ClientMetrics m=new ClientMetrics(start);ObservabilityApi.attach(m);
        require(ObservabilityApi.registerHistogram("sickos.sample.time","ms"),"optional API bind");ObservabilityApi.record("sickos.sample.time",12.5);
        long frameStart=50_000_000L;for(int i=0;i<=120;i++)m.frame(frameStart+i*16_666_666L);
        m.log(true,false,false);m.log(false,true,true);m.log(false,true,false);
        var w=m.drain(start+2_000_000_000L);require(w.points().size()==6,"six metrics");
        var frame=w.points().stream().filter(p->p.name().equals(ClientMetrics.FRAME)).findFirst().orElseThrow();require(frame.count()==120&&Math.abs(frame.sum()-1999.99992)<0.01,"exact frame sum");
        var fps=w.points().stream().filter(p->p.name().equals(ClientMetrics.FPS)).findFirst().orElseThrow();require(fps.sum()==60.0,"exact FPS");
        require(m.drain(start+3_000_000_000L).points().isEmpty(),"delta reset");
        String body=OtlpMetrics.encode(w,"0123456789abcdef01234567");
        require(body.contains("highlight.project_id")&&body.contains("sickos-observability-client")&&!body.contains("@launchdarkly/o11y")&&!body.contains("session.id"),"truthful resource and no session capture");
        CountDownLatch done=new CountDownLatch(1);AtomicReference<String> received=new AtomicReference<>();AtomicReference<String> auth=new AtomicReference<>();
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/v1/metrics",x->{byte[] bytes=x.getRequestBody().readAllBytes();received.set(new String(bytes,StandardCharsets.UTF_8));auth.set(x.getRequestHeaders().getFirst("Authorization"));x.sendResponseHeaders(200,-1);x.close();done.countDown();});server.start();
        try(var relay=RelayTransport.localMock(URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v1/metrics"),"dummy-client-relay-token")){relay.offer(body);require(done.await(5,TimeUnit.SECONDS),"mock OTLP received");require(body.equals(received.get())&&"Bearer dummy-client-relay-token".equals(auth.get()),"exact body and separately scoped auth");}
        finally{server.stop(0);}
        Path output=Path.of(args[0]);Files.writeString(output,body);
        for(int i=0;i<1000;i++)m.bind("sickos.test.p"+i,"ms",false).accept(1);
        require(m.drain(start+4_000_000_000L).points().size()<=ClientMetrics.MAX_SERIES,"bounded cardinality");
        ObservabilityApi.detach();m.close();m.frame(123);m.log(true,true,true);require(m.drain(start+5_000_000_000L).points().isEmpty(),"opt-out no queued data");
        System.out.println("PASS default-off/no-consent, no secret/direct endpoint, FPS/frame/error counters, delta, bounded series, exact mock OTLP/auth, truthful attribution, opt-out");
    }
}
