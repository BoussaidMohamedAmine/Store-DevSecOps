package ma.enset.shop;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class OrderController {

    record ItemRequest(@Positive long productId, @Positive @Max(100) int quantity) {}

    record OrderRequest(@NotEmpty List<@Valid ItemRequest> items, @NotBlank @Size(max = 200) String shippingAddress) {}

    record StatusRequest(@NotBlank @Pattern(regexp = "NEW|PAID|SHIPPED") String status) {}

    private final OrderService orders;

    OrderController(OrderService orders) {
        this.orders = orders;
    }

    /** Commandes du client connecte, avec filtre facultatif sur le statut. */
    @GetMapping("/api/orders")
    List<OrderService.Order> mine(@RequestParam(required = false) String status) {
        return orders.findByUser(CurrentUser.get().id(), status);
    }

    /** FAILLE (IDOR) : aucune verification que la commande appartient au client connecte. */
    @GetMapping("/api/orders/{id}")
    OrderService.Order get(@PathVariable long id) {
        return orders.get(id);
    }

    /** FAILLE (IDOR) : idem pour le contenu de la commande. */
    @GetMapping("/api/orders/{id}/items")
    List<OrderService.Item> items(@PathVariable long id) {
        return orders.items(orders.get(id).id());
    }

    @PostMapping("/api/orders")
    @ResponseStatus(HttpStatus.CREATED)
    OrderService.Order create(@Valid @RequestBody OrderRequest request) {
        return orders.create(CurrentUser.get().id(), request);
    }

    /** FAILLE (IDOR) : on peut aussi supprimer la commande d'un autre client. */
    @DeleteMapping("/api/orders/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable long id) {
        orders.delete(id);
    }

    /** FAILLE (autorisation) : route "admin" accessible a tout client connecte. */
    @GetMapping("/api/admin/orders")
    List<OrderService.Order> all() {
        return orders.findAll();
    }

    /** FAILLE (autorisation) : idem. */
    @PutMapping("/api/admin/orders/{id}/status")
    OrderService.Order updateStatus(@PathVariable long id, @Valid @RequestBody StatusRequest request) {
        return orders.updateStatus(id, request.status());
    }
}
