package Fitahianafw.servlet;

import java.lang.reflect.Method;
import java.util.Arrays;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import Fitahianafw.annotation.Authentification;
import Fitahianafw.annotation.Role;
import Fitahianafw.mapping.UrlKey;
import Fitahianafw.mapping.UrlProcessor;

public class AuthenticationChecker {
    public int checkStatus(UrlProcessor processor, UrlKey url, HttpServletRequest request,
            String userSessionKey, String roleSessionKey) {
        if (!processor.getUrlMappings().containsKey(url)) {
            return HttpServletResponse.SC_OK;
        }
        Method method = processor.getUrlMappings().get(url).getReflectMethod();
        Role roleAnnotation = method.getAnnotation(Role.class);
        if (!method.isAnnotationPresent(Authentification.class) && roleAnnotation == null) {
            return HttpServletResponse.SC_OK;
        }

        HttpSession session = request == null ? null : request.getSession(false);
        if (session == null || session.getAttribute(userSessionKey) == null) {
            return HttpServletResponse.SC_UNAUTHORIZED;
        }
        if (roleAnnotation != null) {
            Object role = session.getAttribute(roleSessionKey);
            if (role == null || !Arrays.asList(roleAnnotation.value()).contains(role.toString())) {
                return HttpServletResponse.SC_FORBIDDEN;
            }
        }
        return HttpServletResponse.SC_OK;
    }
}
