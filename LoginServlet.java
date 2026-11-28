package servlet;

import dao.ClienteDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import modelo.Cliente;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.sql.SQLException;

@WebServlet(name = "LoginServlet", urlPatterns = {"/LoginServlet"})
public class LoginServlet extends HttpServlet {

    private static final Logger logger = LogManager.getLogger(LoginServlet.class);
    private final ClienteDAO clienteDAO = new ClienteDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String usuario = texto(request, "username");
        String password = texto(request, "password");
        String rol = texto(request, "rol").toUpperCase();

        if (usuario.isEmpty() || password.isEmpty() || rol.isEmpty()) {
            logger.warn("Intento de login incompleto | usuario='{}' | rol='{}'", usuario, rol);
            SeguridadUtil.guardarMensaje(request, "flash_error",
                    "Debe ingresar su usuario, contraseña y rol de acceso.");
            response.sendRedirect(request.getContextPath() + "/login.jsp");
            return;
        }

        String rolValidado = autenticarUsuario(usuario, password, rol);
        if (rolValidado == null) {
            logger.warn("Login rechazado | usuario='{}' | rol='{}'", usuario, rol);
            SeguridadUtil.guardarMensaje(request, "flash_error",
                    "Credenciales inválidas o usuario inactivo/no autorizado para el rol seleccionado.");
            response.sendRedirect(request.getContextPath() + "/login.jsp");
            return;
        }

        // Renovar sesión para prevenir fijación de sesión
        HttpSession sesionAnterior = request.getSession(false);
        if (sesionAnterior != null) {
            sesionAnterior.invalidate();
        }

        HttpSession session = request.getSession(true);
        session.setAttribute("usuario", usuario);
        session.setAttribute("rol", rolValidado);
        session.setMaxInactiveInterval(30 * 60); // 30 minutos

        logger.info("Inicio de sesión exitoso | usuario='{}' | rol='{}'", usuario, rolValidado);
        SeguridadUtil.guardarMensaje(request, "flash_success",
                "¡Bienvenido al sistema bancario! Sesión iniciada como " + rolValidado + ".");

        response.sendRedirect(SeguridadUtil.dashboardDe(rolValidado, request.getContextPath()));
    }

    /**
     * Valida las credenciales y el permiso del usuario para el rol solicitado.
     * TODO [Rol 5 - BD/JDBC]: Integrar tabla de usuarios con contraseñas cifradas en MySQL.
     */
    private String autenticarUsuario(String usuario, String password, String rol) {
        switch (rol) {
            case "ADMIN":
                if ("admin".equalsIgnoreCase(usuario) && "admin123".equals(password)) {
                    return "ADMIN";
                }
                return null;

            case "CAJERO":
                if (("cajero".equalsIgnoreCase(usuario) || "cajero1".equalsIgnoreCase(usuario))
                        && "cajero123".equals(password)) {
                    return "CAJERO";
                }
                return null;

            case "CLIENTE":
                try {
                    Cliente cliente = clienteDAO.buscarPorCodigo(usuario.toUpperCase());
                    if (cliente == null) {
                        cliente = clienteDAO.buscarPorDui(usuario);
                    }
                    if (cliente != null && "Activo".equalsIgnoreCase(cliente.getEstado()) && !password.isEmpty()) {
                        return "CLIENTE";
                    }
                } catch (SQLException e) {
                    logger.error("Error al consultar cliente '{}' durante login: {}", usuario, e.getMessage(), e);
                }

                // Credencial de prueba si aún no hay cliente en BD
                if ("cliente".equalsIgnoreCase(usuario) && "cliente123".equals(password)) {
                    return "CLIENTE";
                }
                return null;

            default:
                return null;
        }
    }

    private String texto(HttpServletRequest request, String nombreParametro) {
        String valor = request.getParameter(nombreParametro);
        return valor == null ? "" : valor.trim();
    }
}