package ma.enset.shop;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Le fonctionnement normal de la boutique : doit passer avant ET apres les corrections. */
class ShopFunctionalTest extends ShopTestBase {

    @Test
    void catalogueIsPublic() throws Exception {
        mvc.perform(get("/api/products").param("search", "casque"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Casque audio"));
    }

    @Test
    void searchIgnoresAccentsAndPlural() throws Exception {
        mvc.perform(get("/api/products").param("search", "CLAVIERS mecaniques").param("category", "informatique"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(3));
    }

    @Test
    void adminManagesProducts() throws Exception {
        String admin = login("admin", "admin-demo-2026");
        String body = "{\"name\":\"Souris\",\"description\":\"Souris sans fil\",\"category\":\"informatique\",\"image\":\"souris\",\"price\":150,\"stock\":5}";
        String created = mvc.perform(post("/api/products").header("Authorization", admin)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).get("id").asLong();

        mvc.perform(put("/api/products/" + id).header("Authorization", admin)
                        .contentType("application/json").content(body.replace("150", "99")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.price").value(99));
        mvc.perform(delete("/api/products/" + id).header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/products/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void customerRegistersOrdersAndCancels() throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json")
                        .content("{\"username\":\"carla\",\"password\":\"carla-demo-2026\"}"))
                .andExpect(status().isCreated());
        String carla = login("carla", "carla-demo-2026");

        String created = mvc.perform(post("/api/orders").header("Authorization", carla)
                        .contentType("application/json")
                        .content("{\"items\":[{\"productId\":3,\"quantity\":2}],\"shippingAddress\":\"Rabat\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(1300.0))
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).get("id").asLong();

        mvc.perform(get("/api/orders").param("status", "NEW").header("Authorization", carla))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/orders/" + id + "/items").header("Authorization", carla))
                .andExpect(jsonPath("$[0].quantity").value(2));
        mvc.perform(delete("/api/orders/" + id).header("Authorization", carla)).andExpect(status().isNoContent());
        mvc.perform(get("/api/orders").header("Authorization", carla)).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void negativeQuantityIsRejected() throws Exception {
        mvc.perform(post("/api/orders").header("Authorization", login("bob", "bob-demo-2026"))
                        .contentType("application/json")
                        .content("{\"items\":[{\"productId\":3,\"quantity\":-2}],\"shippingAddress\":\"Rabat\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void apiRequiresLogin() throws Exception {
        mvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/chat").contentType("application/json").content("{\"message\":\"Bonjour\"}"))
                .andExpect(status().isUnauthorized());
    }
}
