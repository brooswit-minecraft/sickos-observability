package io.github.brooswitminecraft.observability.client;

import java.net.URI;
import java.util.function.Supplier;

/** Factory is never touched before explicit enable + consent, including reading runtime config. */
final class ClientGate {
    static RelayTransport open(boolean enabled,boolean consent,String url,Supplier<String> token){
        if(!enabled||!consent||url==null||url.isBlank())return null;
        try{return RelayTransport.owned(URI.create(url),token.get());}catch(RuntimeException ignored){return null;}
    }
}
