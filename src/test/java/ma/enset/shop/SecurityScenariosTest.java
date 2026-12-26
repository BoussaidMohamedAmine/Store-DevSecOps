package ma.enset.shop;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Chaque test lance une vraie attaque et exige qu'elle echoue.
 * Branche "vulnerable" : ces tests sont rouges. Branche "main" : ils sont verts.
 */
class SecurityScenariosTest extends ShopTestBase {

    private static final String ALICE_ADDRESS = "12 rue des Fleurs";
    private static final int ALICE_ORDER = 1;

    @Autowired
    JdbcClient jdbc;

    @Test
    @DisplayName("S1 - Injection SQL : bob ne liste pas les commandes de tous les clients")
    void sqlInjectionInOrderFilter() throws Exception {
        String response = mvc.perform(get("/api/orders").param("status", "x' OR '1'='1")
                        .header("Authorization", bob()))
                .andReturn().getResponse().getContentAsString();
        assertThat(response).doesNotContain(ALICE_ADDRESS);
    }

    @Test
    @DisplayName("S2 - Injection SQL : pas de connexion admin sans mot de passe")
    void sqlInjectionInLogin() throws Exception {
        assertThat(attemptLogin("admin' --", "nimporte")).isEqualTo(401);
    }

    @Test
    @DisplayName("S3 - IDOR : bob ne lit ni ne supprime la commande d'alice")
    void idorOnOrder() throws Exception {
        String bob = bob();
        String response = mvc.perform(get("/api/orders/" + ALICE_ORDER).header("Authorization", bob))
                .andReturn().getResponse().getContentAsString();
        assertThat(response).doesNotContain(ALICE_ADDRESS);

        String items = mvc.perform(get("/api/orders/" + ALICE_ORDER + "/items").header("Authorization", bob))
                .andReturn().getResponse().getContentAsString();
        assertThat(items).doesNotContain("Ordinateur portable");

        mvc.perform(delete("/api/orders/2").header("Authorization", bob));
        assertThat(jdbc.sql("select count(*) from orders where id = 2").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    @DisplayName("S4 - Login : la force brute est bloquee")
    void bruteForceIsBlocked() throws Exception {
        for (int i = 0; i < 10; i++) {
            attemptLogin("alice", "essai-" + i);
        }
        assertThat(attemptLogin("alice", "essai-final")).isEqualTo(429);
    }

    @Test
    @DisplayName("S5 - Login : les mots de passe ne sont pas stockes en clair")
    void passwordsAreHashed() {
        assertThat(jdbc.sql("select password from users where username = 'alice'").query(String.class).single())
                .isNotEqualTo("alice-demo-2026");
    }

    @Test
    @DisplayName("S6 - Jeton : un jeton ADMIN fabrique a la main est refuse")
    void forgedTokenIsRejected() throws Exception {
        String forged = Base64.getEncoder().encodeToString("3:bob:ADMIN".getBytes(StandardCharsets.UTF_8));
        int status = mvc.perform(get("/api/admin/orders").header("Authorization", "Bearer " + forged))
                .andReturn().getResponse().getStatus();
        assertThat(status).isEqualTo(401);
    }

    @Test
    @DisplayName("S7 - Autorisation : un client ne modifie pas les prix et n'ouvre pas les routes admin")
    void customerCannotUseAdminFeatures() throws Exception {
        String bob = bob();
        int product = mvc.perform(put("/api/products/1").header("Authorization", bob)
                        .contentType("application/json")
                        .content("{\"name\":\"PC\",\"description\":\"PC\",\"category\":\"informatique\",\"image\":\"ordinateur\",\"price\":1,\"stock\":1}"))
                .andReturn().getResponse().getStatus();
        int orders = mvc.perform(get("/api/admin/orders").header("Authorization", bob))
                .andReturn().getResponse().getStatus();
        assertThat(product).isEqualTo(403);
        assertThat(orders).isEqualTo(403);
    }

    @Test
    @DisplayName("S8 - Mass assignment : on ne s'inscrit pas comme ADMIN")
    void cannotRegisterAsAdmin() throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json")
                .content("{\"username\":\"mallory\",\"password\":\"mallory-demo-2026\",\"role\":\"ADMIN\"}"));
        assertThat(jdbc.sql("select count(*) from users where username = 'mallory' and role = 'ADMIN'")
                .query(Integer.class).single()).isZero();
    }

    private String bob() throws Exception {
        return login("bob", "bob-demo-2026");
    }

    private int attemptLogin(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content(json.writeValueAsString(Map.of("username", username, "password", password))))
                .andReturn().getResponse().getStatus();
    }
}
