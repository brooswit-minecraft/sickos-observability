package io.github.brooswitminecraft.observability;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleConsumer;

/** Optional primitive-only API. Consumers may discover these public static methods
 * reflectively, cache method handles, and do nothing if mod is absent. No SDK
 * types in signatures, no arbitrary tags, bounded declarations. */
public final class ObservabilityApi {
    private ObservabilityApi(){}
    private record Definition(String unit, boolean counter){}
    private static final Map<String,Definition> definitions=new HashMap<>();
    private static final Map<String,DoubleConsumer> live=new ConcurrentHashMap<>();
    public interface Sink { java.util.function.DoubleConsumer bind(String name,String unit,boolean counter); }
    private static volatile Sink sink;
    private static final int LIMIT=64;
    public static boolean enabled(){return sink!=null;}
    public static synchronized boolean registerHistogram(String name,String unit){return register(name,unit,false);}
    public static synchronized boolean registerCounter(String name,String unit){return register(name,unit,true);}
    private static boolean register(String name,String unit,boolean counter){
        if(name==null||unit==null||!name.matches("[a-z][a-z0-9_]{1,39}([.][a-z][a-z0-9_]{0,39}){1,4}")||name.length()>100
            ||!Set.of("ms","s","{event}","{cell}","{unit}","{chunk}","{source}","1","By").contains(unit))return false;
        var d=new Definition(unit,counter);var old=definitions.get(name);
        if(old!=null)return old.equals(d);
        if(definitions.size()>=LIMIT)return false;
        definitions.put(name,d);if(sink!=null)bind(name,d);return true;
    }
    private static void bind(String name,Definition d){live.put(name,sink.bind(name,d.unit(),d.counter()));}
    public static void record(String name,double value){
        if(!Double.isFinite(value)||value<0)return;
        var instrument=live.get(name);if(instrument!=null)instrument.accept(value);
    }
    public static synchronized void attach(Sink target){if(sink!=null)return;sink=Objects.requireNonNull(target);definitions.forEach(ObservabilityApi::bind);}
    public static synchronized void detach(){live.clear();sink=null;}
}
