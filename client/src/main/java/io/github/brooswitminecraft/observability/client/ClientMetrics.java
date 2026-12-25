package io.github.brooswitminecraft.observability.client;

import io.github.brooswitminecraft.observability.ObservabilityApi;
import java.util.*;
import java.util.function.DoubleConsumer;

/** A bounded, primitive-only delta window. Never receives player names, log text, or stack traces. */
final class ClientMetrics implements ObservabilityApi.Sink {
    static final int MAX_SERIES = 64;
    static final int MAX_SAMPLES = 1_000_000;
    static final double[] BOUNDS = {0,1,5,10,16.67,20,33.33,50,100,250,500,1000,5000};
    static final String FRAME = "minecraft.client.frame_time", FPS = "minecraft.client.fps";
    static final String WARN = "minecraft.client.warning_count", ERROR = "minecraft.client.error_count", EXCEPTION = "minecraft.client.exception_count";
    private final Map<String, Series> series = new LinkedHashMap<>();
    private long firstNanos, lastFrame, frames;
    private boolean active = true;
    private record Definition(String name,String unit,boolean counter) {}
    private static final class Series {
        final Definition definition; final long[] buckets = new long[BOUNDS.length+1];
        long count; double sum;
        Series(Definition d) {definition=d;}
        void clear(){count=0;sum=0;Arrays.fill(buckets,0);}
    }
    record Point(String name,String unit,boolean counter,long count,double sum,long[] buckets) {
        Point { buckets=buckets.clone(); }
        @Override public long[] buckets(){ return buckets.clone(); }
    }
    record Window(long startEpochNanos,long endEpochNanos,List<Point> points) {
        Window { points=List.copyOf(points); }
    }
    ClientMetrics(long epochNanos){firstNanos=epochNanos;bind(FRAME,"ms",false);bind(FPS,"1",false);bind(WARN,"{event}",true);bind(ERROR,"{event}",true);bind(EXCEPTION,"{event}",true);}
    @Override public synchronized DoubleConsumer bind(String name,String unit,boolean counter) {
        if (!active || name==null || name.length()>100 || !name.matches("[a-z][a-z0-9_]{1,39}(\\.[a-z][a-z0-9_]{0,39}){1,4}") || !Set.of("ms","s","{event}","{cell}","{unit}","{chunk}","{source}","1","By").contains(unit)) return v -> {};
        Definition d=new Definition(name,unit,counter); Series found=series.get(name);
        if(found==null){if(series.size()>=MAX_SERIES)return v -> {};found=new Series(d);series.put(name,found);}
        if(!found.definition.equals(d))return v -> {};Series target=found;return v -> record(target,v);
    }
    private synchronized void record(Series s,double value){
        if(!active || !Double.isFinite(value) || value<0 || value>1e12 || s.count>=MAX_SAMPLES || s.sum+value>1e15)return;
        s.count++;s.sum+=value;
        if(!s.definition.counter){int i=0;while(i<BOUNDS.length&&value>BOUNDS[i])i++;s.buckets[i]++;}
    }
    private void increment(String key){Series s=series.get(key);if(s!=null)record(s,1);}
    synchronized void frame(long nanoTime){
        if(!active)return;
        if(lastFrame!=0 && nanoTime>lastFrame){long gap=nanoTime-lastFrame;if(gap<=5_000_000_000L){record(series.get(FRAME),gap/1_000_000.0);frames++;}}
        lastFrame=nanoTime;
    }
    synchronized void log(boolean warn,boolean error,boolean exception){if(!active)return;if(warn)increment(WARN);if(error)increment(ERROR);if(exception)increment(EXCEPTION);}
    synchronized Window drain(long epochNanos){
        if(!active||epochNanos<=firstNanos)return new Window(firstNanos,firstNanos,List.of());
        double seconds=(epochNanos-firstNanos)/1e9;if(frames>0)record(series.get(FPS),frames/seconds);
        List<Point> out=new ArrayList<>();for(Series s:series.values()){if(s.count>0)out.add(new Point(s.definition.name,s.definition.unit,s.definition.counter,s.count,s.sum,s.buckets));s.clear();}
        Window w=new Window(firstNanos,epochNanos,out);firstNanos=epochNanos;frames=0;return w;
    }
    synchronized void close(){active=false;for(Series s:series.values())s.clear();frames=0;lastFrame=0;}
}
