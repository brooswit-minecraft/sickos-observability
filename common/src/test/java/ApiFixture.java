import io.github.brooswitminecraft.observability.ObservabilityApi;
import java.util.*;
class ApiFixture {
 public static void main(String[] args){
  Map<String,Double> observed=new HashMap<>();
  if(ObservabilityApi.enabled())throw new AssertionError();
  if(!ObservabilityApi.registerHistogram("dynamicatmosphere.sources.processed","{source}"))throw new AssertionError();
  if(ObservabilityApi.registerCounter("dynamicatmosphere.sources.processed","{source}"))throw new AssertionError("type changed");
  ObservabilityApi.record("dynamicatmosphere.sources.processed",99);
  if(!observed.isEmpty())throw new AssertionError("disabled");
  ObservabilityApi.attach((name,unit,counter)->v->observed.merge(name,v,Double::sum));
  ObservabilityApi.record("dynamicatmosphere.sources.processed",12);
  ObservabilityApi.record("dynamicatmosphere.sources.processed",Double.NaN);
  ObservabilityApi.record("dynamicatmosphere.sources.processed",-1);
  ObservabilityApi.record("arbitrary.private.player",99);
  if(observed.get("dynamicatmosphere.sources.processed")!=12||observed.size()!=1)throw new AssertionError("invalid/unregistered");
  for(int i=0;i<63;i++)if(!ObservabilityApi.registerCounter("fixture.metric_"+i,"{event}"))throw new AssertionError(i);
  if(ObservabilityApi.registerCounter("fixture.excess","{event}")||ObservabilityApi.registerCounter("fixture invalid","{event}"))throw new AssertionError("cap or invalid");
  ObservabilityApi.detach();
  ObservabilityApi.record("dynamicatmosphere.sources.processed",99);
  if(ObservabilityApi.enabled()||observed.get("dynamicatmosphere.sources.processed")!=12)throw new AssertionError("detach");
  System.out.println("API_PASS pure-Java no SDK, absent sink, idempotent schema, bound64, invalid/unknown rejected, attach/detach");
 }
}
