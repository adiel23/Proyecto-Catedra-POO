package servlet;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;

@WebFilter(filterName = "AutorizacionFilter", urlPatterns = {
        "/jsp/admin/*",
        "/jsp/cajero/*",
        "/jsp/cliente/*",
        "/ClienteServlet",
        "/CuentaServlet",
        "/ReporteServlet",
        "/TransaccionServlet"
})
public class AutorizacionFilter implements Filter {

    private static final Logger logger = LogManager.getLogger(AutorizacionFilter.class);

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        String contextPath = request.getContextPath();
        String uri = request.getRequestURI();
        String path = uri.startsWith(contextPath) ? uri.substring(contextPath.length()) : uri;

        HttpSession session = request.getSession(false);
        String usuario = SeguridadUtil.usuarioActual(request);
        String rol = SeguridadUtil.rolActual(request);

        if (session == null || usuario == null || rol == null || rol.trim().isEmpty()) {
            logger.warn("Acceso denegado por falta de sesión activa a '{}'", path);
            SeguridadUtil.guardarMensaje(request, "flash_error",
                    "Debe iniciar sesión para acceder al sistema.");
            response.sendRedirect(contextPath + "/login.jsp");
            return;
        }

        String rolNorm = rol.trim().toUpperCase();

        // Permitir que un CLIENTE consulte sus propias cuentas vía CuentaServlet?accion=misCuentas
        if ("/CuentaServlet".equals(path) && "misCuentas".equalsIgnoreCase(request.getParameter("accion"))) {
            if ("CLIENTE".equals(rolNorm) || "ADMIN".equals(rolNorm)) {
                chain.doFilter(request, response);
                return;
            }
        }

        boolean permitido = false;
        if (path.startsWith("/jsp/admin/") || "/ClienteServlet".equals(path) ||
                "/CuentaServlet".equals(path) || "/ReporteServlet".equals(path)) {
            permitido = "ADMIN".equals(rolNorm);
        } else if (path.startsWith("/jsp/cajero/")) {
            permitido = "CAJERO".equals(rolNorm);
        } else if (path.startsWith("/jsp/cliente/")) {
            permitido = "CLIENTE".equals(rolNorm);
        } else if ("/TransaccionServlet".equals(path)) {
            permitido = "CAJERO".equals(rolNorm) || "CLIENTE".equals(rolNorm);
        }

        if (!permitido) {
            logger.warn("Permiso denegado | usuario='{}' | rol='{}' | ruta='{}'", usuario, rolNorm, path);
            SeguridadUtil.guardarMensaje(request, "flash_error",
                    "Acceso denegado: no tiene permisos para acceder a esta sección.");
            response.sendRedirect(SeguridadUtil.dashboardDe(rolNorm, contextPath));
            return;
        }

        chain.doFilter(request, response);
    }
}