package ma.enset.shop;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * FAILLE (jeton falsifiable) : le jeton est un simple "id:username:role" en Base64, sans signature.
 * N'importe qui peut fabriquer un jeton ADMIN.
 * FAILLE (autorisation) : le filtre verifie qu'un jeton existe, jamais le role.
 */
@Component
public class AuthFilter extends OncePerRequestFilter {

    static String createToken(CurrentUser user) {
        String raw = user.id() + ":" + user.username() + ":" + user.role();
        return Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        boolean publicRead = request.getMethod().equals("GET") && path.startsWith("/api/products");
        return !path.startsWith("/api/") || path.startsWith("/api/auth/") || publicRead;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        try {
            byte[] raw = Base64.getDecoder().decode(header.substring("Bearer ".length()));
            String[] parts = new String(raw, StandardCharsets.UTF_8).split(":");
            request.setAttribute(CurrentUser.ATTRIBUTE,
                    new CurrentUser(Long.parseLong(parts[0]), parts[1], parts[2]));
        } catch (RuntimeException e) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        chain.doFilter(request, response);
    }
}
