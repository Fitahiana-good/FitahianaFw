package Fitahianafw;

import static org.junit.jupiter.api.Assertions.*;
import Fitahianafw.annotation.*;
import Fitahianafw.mapping.*;
import Fitahianafw.model.MySession;
import Fitahianafw.servlet.AuthenticationChecker;
import Fitahianafw.servlet.listener.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.lang.reflect.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class SessionFrameworkTest {
    static class State {
        String id;
        boolean invalid;
        final Map<String,Object> data=new HashMap<>();
        final Map<String,MySession> registry=new java.util.concurrent.ConcurrentHashMap<>();
        final ServletContext context=(ServletContext)Proxy.newProxyInstance(ServletContext.class.getClassLoader(),new Class[]{ServletContext.class},(p,m,a)->"getAttribute".equals(m.getName())&&FrontServletContextListener.SESSIONS_ATTR.equals(a[0])?registry:null);
        final HttpSession session=(HttpSession)Proxy.newProxyInstance(HttpSession.class.getClassLoader(),new Class[]{HttpSession.class},(p,m,a)->switch(m.getName()) {
            case "getId" -> id;
            case "getServletContext" -> context;
            case "getAttributeNames" -> Collections.enumeration(new ArrayList<>(data.keySet()));
            case "getAttribute" -> data.get(a[0]);
            case "setAttribute" -> {data.put((String)a[0],a[1]);yield null;}
            case "removeAttribute" -> {data.remove(a[0]);yield null;}
            case "invalidate" -> {invalid=true;data.clear();yield null;}
            default -> null;
        });
        State(String id){this.id=id;}
        HttpServletRequest request(){
            return (HttpServletRequest)Proxy.newProxyInstance(HttpServletRequest.class.getClassLoader(),new Class[]{HttpServletRequest.class},(p,m,a)->switch(m.getName()) {
                case "getSession" -> invalid?null:session;
                case "getServletContext" -> context;
                default -> null;
            });
        }
    }
    @Controller public static class SessionController {
        @UrlMapping("/write") public Object write(MySession session){session.setAttribute("nom","Aina");return session.getAttribute("nom");}
        @UrlMapping("/read") public Object read(MySession session){return session.getAttribute("nom");}
        @UrlMapping("/remove") public Object remove(MySession session){session.removeAttribute("nom");return null;}
        @UrlMapping("/destroy") public Object destroy(MySession session){session.destroy();return null;}
        @UrlMapping("/mixed") public Object mixed(MySession session,HttpSession raw){raw.setAttribute("direct","kept");session.setAttribute("wrapped","kept");return raw;}
        @UrlMapping("/failure") public void failure(MySession session){session.setAttribute("uncommitted",true);throw new IllegalArgumentException("failure");}
        @UrlMapping("/private") @Authentification public void privatePage(){}
        @UrlMapping("/admin") @Role({"admin","editor"}) public void adminPage(){}
    }
    UrlProcessor processor()throws Exception {var processor=new UrlProcessor();processor.processAnnotatedClass(SessionController.class);return processor;}
    Object execute(UrlProcessor p,String path,State state)throws Exception {return p.executeRequest(new UrlKey(path,UrlHTTPMethod.GET),state.request());}

    @Test void customSessionsPersistRemainIsolatedAndSupportRemovalAndDestruction()throws Exception {
        var p=processor();var first=new State("one");var second=new State("two");
        assertEquals("Aina",execute(p,"/write",first));
        assertEquals("Aina",execute(p,"/read",first));assertNull(execute(p,"/read",second));
        execute(p,"/remove",first);assertFalse(first.data.containsKey("nom"));
        execute(p,"/write",first);assertTrue(first.registry.containsKey("one"));
        execute(p,"/destroy",first);assertTrue(first.invalid);assertTrue(first.registry.isEmpty());assertTrue(first.data.isEmpty());
    }
    @Test void rawSessionInjectionAndCustomChangesCanCoexist()throws Exception {
        var p=processor();var state=new State("one");assertSame(state.session,execute(p,"/mixed",state));
        assertEquals(Map.of("direct","kept","wrapped","kept"),state.data);
    }
    @Test void concurrentSnapshotsDoNotEraseUnrelatedSessionChanges() {
        var state=new State("one");state.data.put("existing","same");
        var first=new MySession(state.session);var second=new MySession(state.session);
        first.setAttribute("alpha",1);second.getSessionData().put("beta",2);
        first.applyTo(state.session);second.applyTo(state.session);
        assertEquals(Map.of("existing","same","alpha",1,"beta",2),state.data);
        var third=new MySession(state.session);third.setAttribute("alpha",null);third.applyTo(state.session);
        assertFalse(state.data.containsKey("alpha"));assertEquals(2,state.data.get("beta"));
    }
    @Test void controllerFailureDoesNotCommitCustomSessionChanges()throws Exception {
        var state=new State("one");var p=processor();
        assertThrows(InvocationTargetException.class,()->execute(p,"/failure",state));
        assertFalse(state.data.containsKey("uncommitted"));
    }
    @Test void sessionLifecycleMigratesIdsAndCleansExpiredSessions() {
        var state=new State("old");var data=new MySession();state.registry.put("old",data);
        var listener=new SessionLifecycleListener();state.id="new";
        listener.sessionIdChanged(new HttpSessionEvent(state.session),"old");
        assertFalse(state.registry.containsKey("old"));assertSame(data,state.registry.get("new"));
        listener.sessionDestroyed(new HttpSessionEvent(state.session));assertTrue(state.registry.isEmpty());
    }
    @Test void authenticationAndRoleChecksUseConfiguredKeysWithoutCreatingSessions()throws Exception {
        var p=processor();var checker=new AuthenticationChecker();var state=new State("one");
        var privateUrl=new UrlKey("/private",UrlHTTPMethod.GET);var adminUrl=new UrlKey("/admin",UrlHTTPMethod.GET);
        HttpServletRequest anonymous=(HttpServletRequest)Proxy.newProxyInstance(HttpServletRequest.class.getClassLoader(),new Class[]{HttpServletRequest.class},(proxy,m,a)->{
            if("getSession".equals(m.getName())){assertArrayEquals(new Object[]{false},a);return null;}return null;
        });
        assertEquals(200,checker.checkStatus(p,new UrlKey("/read",UrlHTTPMethod.GET),anonymous,"account","permission"));
        assertEquals(200,checker.checkStatus(p,new UrlKey("/missing",UrlHTTPMethod.GET),anonymous,"account","permission"));
        assertEquals(401,checker.checkStatus(p,privateUrl,anonymous,"account","permission"));
        assertEquals(401,checker.checkStatus(p,adminUrl,state.request(),"account","permission"));
        state.data.put("account","Aina");
        assertEquals(200,checker.checkStatus(p,privateUrl,state.request(),"account","permission"));
        assertEquals(403,checker.checkStatus(p,adminUrl,state.request(),"account","permission"));
        state.data.put("permission","membre");assertEquals(403,checker.checkStatus(p,adminUrl,state.request(),"account","permission"));
        state.data.put("permission","editor");assertEquals(200,checker.checkStatus(p,adminUrl,state.request(),"account","permission"));
    }
}
