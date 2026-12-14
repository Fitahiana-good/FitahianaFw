package Fitahianafw.servlet.listener;

import Fitahianafw.annotation.Controller;
import Fitahianafw.mapping.UrlProcessor;
import Fitahianafw.util.ClasspathScanner;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

@WebListener
public class FrontServletContextListener implements ServletContextListener {
    public static final String URL_PROCESSOR_ATTR = "urlProcessor";
    public static final String SESSIONS_ATTR = "sessions";
    public static final String USER_SESSION_KEY_PARAM = "auth.user-session-key";
    public static final String USER_SESSION_KEY_ATTR = "userSessionKey";
    public static final String ROLE_SESSION_KEY_PARAM = "auth.role-session-key";
    public static final String ROLE_SESSION_KEY_ATTR = "roleSessionKey";
    public static final String CONTROLLER_PACKAGE = "CONTROLLER_PACKAGE";

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        ServletContext context = sce.getServletContext();
        context.setAttribute(USER_SESSION_KEY_ATTR, parameter(context,USER_SESSION_KEY_PARAM,"utilisateur"));
        context.setAttribute(ROLE_SESSION_KEY_ATTR, parameter(context,ROLE_SESSION_KEY_PARAM,"role"));
        context.setAttribute(SESSIONS_ATTR, new java.util.concurrent.ConcurrentHashMap<String,Fitahianafw.model.MySession>());
        String controllerPackage = context.getInitParameter(CONTROLLER_PACKAGE);
        if (controllerPackage == null || controllerPackage.isBlank()) {
            controllerPackage = "Fitahianafw";
        }

        UrlProcessor urlProcessor = new UrlProcessor();
        try {
            for (Class<?> controllerClass : ClasspathScanner.getClassesAnnotatedWith(
                    Controller.class, controllerPackage)) {
                urlProcessor.processAnnotatedClass(controllerClass);
            }
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de l'initialisation du UrlProcessor", e);
        }

        context.setAttribute(URL_PROCESSOR_ATTR, urlProcessor);
    }

    private static String parameter(ServletContext context,String key,String fallback){
        String value=context.getInitParameter(key);return value==null||value.isBlank()?fallback:value;
    }
    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        Object registry=sce.getServletContext().getAttribute(SESSIONS_ATTR);
        if(registry instanceof java.util.Map<?,?> sessions)sessions.clear();
    }
}
