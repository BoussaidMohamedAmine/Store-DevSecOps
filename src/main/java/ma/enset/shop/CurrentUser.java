package ma.enset.shop;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/** Utilisateur connecte, lu depuis le jeton par {@link AuthFilter}. */
public record CurrentUser(long id, String username, String role) {

    static final String ATTRIBUTE = "currentUser";

    public static CurrentUser get() {
        return (CurrentUser) RequestContextHolder.currentRequestAttributes()
                .getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
    }
}
