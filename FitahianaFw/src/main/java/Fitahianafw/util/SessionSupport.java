package Fitahianafw.util;
import Fitahianafw.model.MySession;
import Fitahianafw.servlet.listener.FrontServletContextListener;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
public final class SessionSupport {
    private SessionSupport(){}
    @SuppressWarnings("unchecked")
    private static Map<String,MySession> registry(HttpServletRequest request){
        return (Map<String,MySession>)request.getServletContext().getAttribute(FrontServletContextListener.SESSIONS_ATTR);
    }
    public static MySession read(HttpServletRequest request){
        if(request==null)return new MySession();
        var session=request.getSession();var data=new MySession(session);var registry=registry(request);
        if(registry!=null)registry.put(session.getId(),data);
        return data;
    }
    public static void sync(MySession data,HttpServletRequest request){
        if(request==null)return;
        var session=request.getSession(false);if(session==null)return;
        var registry=registry(request);
        if(data.isDestroyed()){
            if(registry!=null)registry.remove(session.getId());session.invalidate();return;
        }
        data.applyTo(session);
        if(registry!=null)registry.put(session.getId(),data);
    }
}
