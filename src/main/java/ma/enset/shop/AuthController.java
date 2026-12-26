package ma.enset.shop;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    // Pas de champ "role" : tout nouvel inscrit est CUSTOMER. BCrypt ignore ce qui depasse 72 octets.
    record RegisterRequest(@NotBlank @Pattern(regexp = "[A-Za-z0-9_.-]{3,50}") String username,
                           @NotBlank @Size(min = 12, max = 72) String password) {}

    record LoginRequest(@NotBlank @Size(max = 50) String username, @NotBlank @Size(max = 72) String password) {}

    private record Account(long id, String username, String password, String role) {}

    private final RateLimiter attempts = new RateLimiter(5, Duration.ofMinutes(15));
    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwt;
    private final String unknownUserHash;

    AuthController(JdbcClient jdbc, PasswordEncoder passwords, JwtEncoder jwt) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.jwt = jwt;
        this.unknownUserHash = passwords.encode("compte-inexistant");
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    void register(@Valid @RequestBody RegisterRequest request) {
        try {
            jdbc.sql("insert into users(username, password, role) values (?, ?, 'CUSTOMER')")
                    .params(request.username(), passwords.encode(request.password())).update();
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    @PostMapping("/login")
    Map<String, String> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        // Nom + adresse IP : un attaquant ne peut pas bloquer le compte de quelqu'un d'autre a distance
        String key = request.username().toLowerCase() + "|" + http.getRemoteAddr();
        if (!attempts.tryAcquire(key)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }
        // Requete preparee : la saisie reste une donnee, jamais du SQL
        Account account = jdbc.sql("select id, username, password, role from users where username = ?")
                .param(request.username()).query(Account.class).optional().orElse(null);
        // Le hash est calcule meme si le compte n'existe pas, pour que le temps de reponse ne le revele pas
        boolean valid = passwords.matches(request.password(), account == null ? unknownUserHash : account.password());
        if (account == null || !valid) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        attempts.reset(key);
        return Map.of("token", createToken(account), "username", account.username(), "role", account.role());
    }

    private String createToken(Account account) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .subject(String.valueOf(account.id()))
                .claim("username", account.username())
                .claim("role", account.role())
                .issuedAt(now)
                .expiresAt(now.plus(Duration.ofMinutes(30)))
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwt.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
