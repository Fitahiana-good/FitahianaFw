package Fitahianafw.servlet;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Map;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import Fitahianafw.err.UrlNotSupportedException;
import Fitahianafw.err.ParameterBindingException;
import Fitahianafw.mapping.UrlHTTPMethod;
import Fitahianafw.mapping.UrlKey;
import Fitahianafw.mapping.UrlProcessor;
import Fitahianafw.model.ModelView;
import Fitahianafw.model.ApiResponse;
import Fitahianafw.util.JsonSerializer;
import Fitahianafw.servlet.listener.FrontServletContextListener;

@jakarta.servlet.annotation.MultipartConfig(maxFileSize = 10 * 1024 * 1024, maxRequestSize = 11 * 1024 * 1024, fileSizeThreshold = 1024 * 1024)
public class FrontServletController extends HttpServlet {
    private UrlProcessor urlProcessor;
    private String userSessionKey;
    private String roleSessionKey;
    private final AuthenticationChecker authenticationChecker = new AuthenticationChecker();

    @Override
    public void init() throws ServletException {
        urlProcessor = (UrlProcessor) getServletContext().getAttribute(FrontServletContextListener.URL_PROCESSOR_ATTR);
        userSessionKey = (String)getServletContext().getAttribute(FrontServletContextListener.USER_SESSION_KEY_ATTR);
        roleSessionKey = (String)getServletContext().getAttribute(FrontServletContextListener.ROLE_SESSION_KEY_ATTR);
        if (urlProcessor == null) {
            throw new ServletException("UrlProcessor introuvable dans le ServletContext");
        }
    }

    private Object executeRequest(HttpServletRequest request)
            throws UrlNotSupportedException, ReflectiveOperationException, ServletException, IOException {
        String uri = getRequestedUrl(request);
        UrlHTTPMethod method = UrlHTTPMethod.buildUrlHTTPMethod(request.getMethod());
        return urlProcessor.executeRequest(new UrlKey(uri, method), request);
    }

    private String getRequestedUrl(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String context = request.getContextPath();
        return uri.substring(context.length());
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        processRequest(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        processRequest(request, response);
    }

    private void processRequest(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/html;charset=UTF-8");
        try {
            request.setCharacterEncoding("UTF-8");
            UrlKey url = new UrlKey(getRequestedUrl(request),UrlHTTPMethod.buildUrlHTTPMethod(request.getMethod()));
            int accessStatus=authenticationChecker.checkStatus(urlProcessor,url,request,userSessionKey,roleSessionKey);
            if(accessStatus != HttpServletResponse.SC_OK){
                response.sendError(accessStatus,accessStatus==401?"Connexion requise":"Rôle insuffisant");return;
            }
            if (request.getContentType() != null && request.getContentType().toLowerCase(java.util.Locale.ROOT).startsWith("multipart/form-data")) {
                try { request.getParts(); }
                catch (IllegalStateException e) { response.sendError(413,"Fichier ou requête trop volumineux"); return; }
                catch (ServletException e) { response.sendError(400,"Formulaire multipart invalide"); return; }
            }
            Object result = executeRequest(request);
            if (result instanceof ApiResponse api) {
                String json = JsonSerializer.toJson(api.getData());
                response.setStatus(api.getStatus());
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(json);
            } else if (result instanceof ModelView modelView) {
                forwardToView(request, response, modelView);
            } else if (result == null) {
                writeHtml(response, "Exécution réussie",
                        "La méthode du contrôleur a été exécutée correctement.");
            } else {
                writeHtml(response, "Résultat", escapeHtml(String.valueOf(result)));
            }
        } catch (ParameterBindingException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            writeHtml(response, "400 - Paramètre invalide", escapeHtml(e.getMessage()));
        } catch (UrlNotSupportedException e) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            writeHtml(response, "404 - Route introuvable", "La route demandée n'est pas supportée.");
        } catch (ReflectiveOperationException e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            writeHtml(response, "500 - Erreur interne", "Impossible d'exécuter la méthode du contrôleur.");
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            writeHtml(response, "500 - Erreur interne", "Une erreur interne est survenue.");
        }
    }

    private void forwardToView(HttpServletRequest request, HttpServletResponse response, ModelView modelView)
            throws ServletException, IOException {
        for (Map.Entry<String, Object> entry : modelView.getData().entrySet()) {
            request.setAttribute(entry.getKey(), entry.getValue());
        }
        request.getRequestDispatcher(buildJspPath(modelView.getViewName())).forward(request, response);
    }

    private String buildJspPath(String viewName) {
        if (viewName == null || viewName.isBlank()) {
            return "/index.jsp";
        }
        String jspPath = viewName.startsWith("/") ? viewName : "/" + viewName;
        return jspPath.endsWith(".jsp") ? jspPath : jspPath + ".jsp";
    }

    private void writeHtml(HttpServletResponse response, String title, String message) throws IOException {
        PrintWriter out = response.getWriter();
        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\"><head><meta charset=\"UTF-8\"><title>"
                + escapeHtml(title) + "</title></head><body>");
        out.println("<h1>" + escapeHtml(title) + "</h1><p>" + message + "</p>");
        out.println("</body></html>");
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
