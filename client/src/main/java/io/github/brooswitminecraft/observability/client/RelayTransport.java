package io.github.brooswitminecraft.observability.client;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Explicit owned collector only. No default endpoint, redirect, cookies, or server SDK credentials.
 * The externally configured scoped relay token authenticates the client to the owner's relay. */
final class RelayTransport implements AutoCloseable {
    private final URI target; private final String token; private final HttpClient client;
    private final ThreadPoolExecutor worker; private final AtomicBoolean closed=new AtomicBoolean();
    private RelayTransport(URI target,String token,boolean mock){
        if(target==null||target.getHost()==null||target.getUserInfo()!=null||target.getQuery()!=null||target.getFragment()!=null||!target.getPath().equals("/v1/metrics"))throw new IllegalArgumentException("exact collector /v1/metrics URL required");
        String host=target.getHost().toLowerCase(java.util.Locale.ROOT);
        if(host.equals("launchdarkly.com")||host.endsWith(".launchdarkly.com"))throw new IllegalArgumentException("direct vendor endpoint unsupported");
        if(!"https".equals(target.getScheme()) && !(mock&&"http".equals(target.getScheme())&&host.equals("127.0.0.1")))throw new IllegalArgumentException("HTTPS collector required");
        if(token==null||!token.matches("[A-Za-z0-9._~-]{16,256}")||token.startsWith("sdk-")||token.startsWith("mob-"))throw new IllegalArgumentException("scoped collector token required, never vendor SDK keys");
        this.target=target;this.token=token;
        client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER).build();
        worker=new ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(1),r->{Thread t=new Thread(r,"sickos-client-telemetry");t.setDaemon(true);return t;},new ThreadPoolExecutor.DiscardPolicy());
    }
    static RelayTransport owned(URI target,String token){return new RelayTransport(target,token,false);}
    static RelayTransport localMock(URI target,String dummy){return new RelayTransport(target,dummy,true);}
    void offer(String body){if(closed.get()||body==null||body.length()>131072)return;worker.execute(()->{
        if(closed.get())return;
        try{client.send(HttpRequest.newBuilder(target).timeout(Duration.ofSeconds(4)).header("Content-Type","application/json").header("Authorization","Bearer "+token).POST(HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.discarding());}
        catch(Exception ignored){if(ignored instanceof InterruptedException)Thread.currentThread().interrupt();} // fail open, no log recursion, no retries
    });}
    @Override public void close(){if(closed.compareAndSet(false,true)){worker.shutdownNow();client.shutdownNow();}}
}
