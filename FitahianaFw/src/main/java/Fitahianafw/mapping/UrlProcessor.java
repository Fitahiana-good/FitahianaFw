package Fitahianafw.mapping;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import Fitahianafw.annotation.Controller;
import Fitahianafw.annotation.UrlMapping;
import Fitahianafw.err.UrlAlreadyDefinedException;
import Fitahianafw.err.UrlNotSupportedException;
import Fitahianafw.util.interfaces.AnnotatedClassesProcessor;
import Fitahianafw.util.ParameterBinder;
import jakarta.servlet.http.HttpServletRequest;

public class UrlProcessor implements AnnotatedClassesProcessor {
    private final List<Class<?>> controllerClasses = new ArrayList<>();
    private final HashMap<UrlKey, UrlControllerMap> urlMappings = new HashMap<>();

    @Override
    public void processAnnotatedClass(Class<?> clazz) throws ReflectiveOperationException, UrlAlreadyDefinedException {
        if (!clazz.isAnnotationPresent(Controller.class)) {
            return;
        }

        controllerClasses.add(clazz);
        for (Method method : clazz.getDeclaredMethods()) {
            if (!method.isAnnotationPresent(UrlMapping.class)) {
                continue;
            }

            UrlMapping mapping = method.getAnnotation(UrlMapping.class);
            method.setAccessible(true);
            UrlKey key = new UrlKey(mapping.value(), mapping.httpMethod());
            if (urlMappings.containsKey(key)) {
                throw new UrlAlreadyDefinedException(key, urlMappings.get(key));
            }
            urlMappings.put(key, new UrlControllerMap(method, clazz));
        }
    }

    public Object executeRequest(UrlKey url) throws UrlNotSupportedException, ReflectiveOperationException {
        try { return executeRequest(url, null); }
        catch (jakarta.servlet.ServletException | java.io.IOException e) {
            throw new IllegalStateException("Lecture du fichier impossible", e);
        }
    }

    public Object executeRequest(UrlKey url, HttpServletRequest request)
            throws UrlNotSupportedException, ReflectiveOperationException, jakarta.servlet.ServletException, java.io.IOException {
        if (!urlMappings.containsKey(url)) {
            throw new UrlNotSupportedException(url, urlMappings);
        }
        UrlControllerMap mapping = urlMappings.get(url);
        Object[] arguments = ParameterBinder.resolveArguments(mapping.getReflectMethod(), request);
        Object result = mapping.getReflectMethod().invoke(mapping.getPrototypeSeed(), arguments);
        java.util.Set<Object> synchronizedSessions = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for(Object argument : arguments) {
            if(argument instanceof Fitahianafw.model.MySession data && synchronizedSessions.add(data))
                Fitahianafw.util.SessionSupport.sync(data,request);
        }
        return result;
    }

    public List<Class<?>> getControllerClasses() {
        return controllerClasses;
    }

    public HashMap<UrlKey, UrlControllerMap> getUrlMappings() {
        return urlMappings;
    }
}
