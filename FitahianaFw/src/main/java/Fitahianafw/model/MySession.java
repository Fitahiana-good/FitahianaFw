package Fitahianafw.model;
import jakarta.servlet.http.HttpSession;
import java.util.*;
/** Données de session d'une invocation ; seules les modifications sont synchronisées. */
public class MySession {
    private final Map<String,Object> sessionData = new HashMap<>();
    private final Map<String,Object> original = new HashMap<>();
    private boolean destroyed;
    public MySession() {}
    public MySession(HttpSession session) {
        for(String key:Collections.list(session.getAttributeNames())) sessionData.put(key,session.getAttribute(key));
        original.putAll(sessionData);
    }
    public Map<String,Object> getSessionData(){ return sessionData; }
    public Object getAttribute(String key){ return sessionData.get(key); }
    public void setAttribute(String key,Object value){
        if(destroyed)throw new IllegalStateException("La session est détruite");
        if(value==null) sessionData.remove(key); else sessionData.put(key,value);
    }
    public void removeAttribute(String key){ sessionData.remove(key); }
    public void destroy(){ sessionData.clear(); destroyed=true; }
    public boolean isDestroyed(){ return destroyed; }
    public void applyTo(HttpSession session){
        for(String key:original.keySet()) if(!sessionData.containsKey(key)) session.removeAttribute(key);
        for(var entry:sessionData.entrySet())
            if(!original.containsKey(entry.getKey()) || !Objects.equals(original.get(entry.getKey()),entry.getValue()))
                session.setAttribute(entry.getKey(),entry.getValue());
        original.clear();original.putAll(sessionData);
    }
}
