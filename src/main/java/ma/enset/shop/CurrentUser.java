package ma.enset.shop;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** Utilisateur connecte, lu depuis le jeton JWT dont Spring Security a verifie la signature. */
public record CurrentUser(long id, String username, String role) {

    public static CurrentUser get() {
        Jwt jwt = (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return new CurrentUser(Long.parseLong(jwt.getSubject()),
                jwt.getClaimAsString("username"), jwt.getClaimAsString("role"));
    }
}
