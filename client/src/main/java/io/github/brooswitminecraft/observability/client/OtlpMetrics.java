package io.github.brooswitminecraft.observability.client;

import java.util.*;

/** Standard OTLP/HTTP JSON metric encoding. Public project identifier metadata is optional.
 * Shape informed by the published Apache-2.0 browser adapter; this independent JVM
 * adapter never claims to be the browser distribution or attaches browser/session metadata. */
final class OtlpMetrics {
    static boolean isPublicId(String value){return value!=null&&(value.matches("[a-fA-F0-9]{24}")||value.matches("mob-[A-Za-z0-9_-]{16,124}"));}
    private static String attr(String key,String value){return "{\"key\":\""+key+"\",\"value\":{\"stringValue\":\""+value+"\"}}";}
    static String encode(ClientMetrics.Window window,String publicId){
        if(publicId!=null&&!publicId.isBlank()&&!isPublicId(publicId))throw new IllegalArgumentException("not a public client ID/mobile key");
        String resource=attr("service.name","sickos-minecraft-client")+","+attr("telemetry.distro.name","sickos-observability-client")+","+attr("telemetry.distro.version","0.1.0")+","+attr("telemetry.sdk.language","java");
        if(publicId!=null&&!publicId.isBlank())resource+=","+attr("highlight.project_id",publicId);
        StringJoiner metrics=new StringJoiner(",");
        String timing="\"startTimeUnixNano\":\""+window.startEpochNanos()+"\",\"timeUnixNano\":\""+window.endEpochNanos()+"\"";
        for(ClientMetrics.Point point:window.points()){
            String prefix="{\"name\":\""+point.name()+"\",\"unit\":\""+point.unit()+"\",";
            if(point.counter()) metrics.add(prefix+"\"sum\":{\"aggregationTemporality\":1,\"isMonotonic\":true,\"dataPoints\":[{"+timing+",\"asDouble\":"+point.sum()+"}]}}");
            else {
                StringJoiner bounds=new StringJoiner(","),counts=new StringJoiner(",");for(double bound:ClientMetrics.BOUNDS)bounds.add(Double.toString(bound));for(long count:point.buckets())counts.add("\""+count+"\"");
                metrics.add(prefix+"\"histogram\":{\"aggregationTemporality\":1,\"dataPoints\":[{"+timing+",\"count\":\""+point.count()+"\",\"sum\":"+point.sum()+",\"explicitBounds\":["+bounds+"],\"bucketCounts\":["+counts+"]}]}}");
            }
        }
        return "{\"resourceMetrics\":[{\"resource\":{\"attributes\":["+resource+"]},\"scopeMetrics\":[{\"scope\":{\"name\":\"sickos.observability.client\"},\"metrics\":["+metrics+"]}]}]}";
    }
}
