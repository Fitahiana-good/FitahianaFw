package Fitahianafw.util;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import Fitahianafw.err.ParameterBindingException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.Part;
import jakarta.servlet.ServletException;
import java.io.IOException;

public final class ParameterBinder {
    private ParameterBinder() {
    }

    public static Object[] resolveArguments(Method method, HttpServletRequest request)
            throws ReflectiveOperationException, ServletException, IOException {
        Parameter[] parameters = method.getParameters();
        Object[] arguments = new Object[parameters.length];
        Fitahianafw.model.MySession sessionData = null;
        for (int i = 0; i < parameters.length; i++) {
            Parameter parameter = parameters[i];
            Class<?> type = parameter.getType();
            if (type == HttpServletRequest.class) {
                arguments[i] = request;
                continue;
            }
            if (type == jakarta.servlet.http.HttpSession.class) {
                arguments[i] = request == null ? null : request.getSession();
                continue;
            }
            if (type == Fitahianafw.model.MySession.class) {
                if(sessionData == null) sessionData = SessionSupport.read(request);
                arguments[i] = sessionData;
                continue;
            }
            if (type == Part.class) {
                arguments[i] = readPart(request, parameter.getName());
                continue;
            }
            if (!isSimpleType(type)) {
                arguments[i] = fillObject(type, parameter.getName(), request);
                continue;
            }
            if (!parameter.isNamePresent()) {
                throw new IllegalArgumentException("Configurer <parameters>true</parameters> dans le pom.xml du contrôleur : "
                        + method.getName());
            }
            String name = parameter.getName();
            arguments[i] = convert(request == null ? null : request.getParameter(name), type, name);
        }
        return arguments;
    }

    private static Object fillObject(Class<?> type, String prefix, HttpServletRequest request)
            throws ReflectiveOperationException, ServletException, IOException {
        // Comme dans NathaFw, l'objet doit avoir un constructeur sans argument.
        Object instance = type.getDeclaredConstructor().newInstance();
        for (Class<?> current = type; current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (field.isSynthetic() || Modifier.isStatic(field.getModifiers())
                        || Modifier.isFinal(field.getModifiers())) {
                    continue;
                }
                if (field.getType() == Part.class) {
                    Part part = readPart(request, prefix + "." + field.getName());
                    if (part == null) part = readPart(request, field.getName());
                    if (part != null) { field.setAccessible(true); field.set(instance, part); }
                    continue;
                }
                String value = request == null ? null : request.getParameter(prefix + "." + field.getName());
                if (value == null && request != null) value = request.getParameter(field.getName());
                if (value == null) {
                    continue;
                }
                if (!isSimpleType(field.getType())) {
                    throw new IllegalArgumentException("Type de champ non supporté : "
                            + type.getName() + "." + field.getName());
                }
                Object converted = convert(value, field.getType(), field.getName());
                field.setAccessible(true);
                field.set(instance, converted);
            }
        }
        return instance;
    }

    private static Part readPart(HttpServletRequest request, String name) throws IOException, ServletException {
        if (request == null || request.getContentType() == null
                || !request.getContentType().toLowerCase(java.util.Locale.ROOT).startsWith("multipart/form-data")) return null;
        return request.getPart(name);
    }

    private static boolean isSimpleType(Class<?> type) {
        return type.isPrimitive() || type == String.class || type == Byte.class || type == Short.class
                || type == Integer.class || type == Long.class || type == Float.class || type == Double.class
                || type == Boolean.class || type == Character.class;
    }

    private static Object convert(String value, Class<?> type, String name) {
        if (value == null || (value.isEmpty() && type != String.class)) {
            if (type.isPrimitive()) {
                throw new ParameterBindingException("Paramètre obligatoire manquant : " + name);
            }
            return null;
        }
        try {
            if (type == String.class) return value;
            if (type == byte.class || type == Byte.class) return Byte.parseByte(value);
            if (type == short.class || type == Short.class) return Short.parseShort(value);
            if (type == int.class || type == Integer.class) return Integer.parseInt(value);
            if (type == long.class || type == Long.class) return Long.parseLong(value);
            if (type == float.class || type == Float.class) return Float.parseFloat(value);
            if (type == double.class || type == Double.class) return Double.parseDouble(value);
            if (type == boolean.class || type == Boolean.class) {
                if ("true".equalsIgnoreCase(value)) return true;
                if ("false".equalsIgnoreCase(value)) return false;
                throw new IllegalArgumentException("Booléen attendu : true ou false");
            }
            if (type == char.class || type == Character.class) {
                if (value.length() == 1) return value.charAt(0);
                throw new IllegalArgumentException("Un seul caractère attendu");
            }
        } catch (IllegalArgumentException e) {
            throw new ParameterBindingException("Valeur invalide pour le paramètre " + name
                    + " (" + type.getSimpleName() + ")", e);
        }
        throw new IllegalArgumentException("Type de conversion non supporté : " + type.getName());
    }
}
