package ma.enset.shop;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** FAILLE (mass assignment) : le client peut choisir son propre role a l'inscription. */
    record RegisterRequest(@NotBlank String username, @NotBlank String password, String role) {}

    record LoginRequest(@NotBlank String username, @NotBlank String password) {}

    private final JdbcTemplate jdbc;

    AuthController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    void register(@Valid @RequestBody RegisterRequest request) {
        String role = request.role() == null ? "CUSTOMER" : request.role();
        // FAILLE : mot de passe stocke en clair
        jdbc.update("insert into users(username, password, role) values (?, ?, ?)",
                request.username(), request.password(), role);
    }

    /** FAILLE (login) : aucune limite de tentatives, la force brute est possible. */
    @PostMapping("/login")
    Map<String, String> login(@Valid @RequestBody LoginRequest request) {
        // FAILLE (injection SQL) : username = "admin' --" connecte sans mot de passe
        String sql = "select id, username, role from users where username = '" + request.username()
                + "' and password = '" + request.password() + "'";
        List<CurrentUser> users = jdbc.query(sql, (rs, i) ->
                new CurrentUser(rs.getLong("id"), rs.getString("username"), rs.getString("role")));
        if (users.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides");
        }
        CurrentUser user = users.getFirst();
        return Map.of("token", AuthFilter.createToken(user), "username", user.username(), "role", user.role());
    }
}
