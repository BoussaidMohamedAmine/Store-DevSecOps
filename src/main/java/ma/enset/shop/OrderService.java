package ma.enset.shop;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class OrderService {

    public record Order(long id, long userId, String status, BigDecimal total, int discountPercent,
                        String shippingAddress, LocalDateTime createdAt) {}

    public record Item(long productId, String productName, int quantity, BigDecimal unitPrice, String image) {}

    private static final String COLUMNS = "id, user_id, status, total, discount_percent, shipping_address, created_at";

    private final JdbcClient jdbc;
    private final ProductService products;

    OrderService(JdbcClient jdbc, ProductService products) {
        this.jdbc = jdbc;
        this.products = products;
    }

    List<Order> findByUser(long userId, String status) {
        // Requete preparee : le statut est transmis comme une donnee, jamais colle dans le SQL
        if (status == null) {
            return jdbc.sql("select " + COLUMNS + " from orders where user_id = ? order by id")
                    .param(userId).query(Order.class).list();
        }
        return jdbc.sql("select " + COLUMNS + " from orders where user_id = ? and status = ? order by id")
                .params(userId, status).query(Order.class).list();
    }

    List<Order> findAll() {
        return jdbc.sql("select " + COLUMNS + " from orders order by id").query(Order.class).list();
    }

    /** Renvoie 404 si la commande n'existe pas OU appartient a un autre client, sans dire lequel des deux. */
    Order get(long userId, long id) {
        return jdbc.sql("select " + COLUMNS + " from orders where id = ? and user_id = ?").params(id, userId)
                .query(Order.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** L'appelant doit deja avoir verifie l'acces a la commande. L'image est null si le produit a ete supprime. */
    List<Item> items(long orderId) {
        return jdbc.sql("""
                        select i.*, p.image from order_items i left join products p on p.id = i.product_id
                        where i.order_id = ?""")
                .param(orderId).query(Item.class).list();
    }

    @Transactional
    Order create(long userId, OrderController.OrderRequest request) {
        BigDecimal total = BigDecimal.ZERO;
        var key = new GeneratedKeyHolder();
        jdbc.sql("insert into orders(user_id, status, total, shipping_address) values (?, 'NEW', 0, ?)")
                .params(userId, request.shippingAddress()).update(key, "id");
        long orderId = key.getKeyAs(Long.class);

        for (var item : request.items()) {
            // Le prix vient toujours de la base, jamais du client
            var product = products.get(item.productId());
            int updated = jdbc.sql("update products set stock = stock - ? where id = ? and stock >= ?")
                    .params(item.quantity(), item.productId(), item.quantity()).update();
            if (updated == 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Stock insuffisant");
            }
            jdbc.sql("""
                            insert into order_items(order_id, product_id, product_name, quantity, unit_price)
                            values (?, ?, ?, ?, ?)""")
                    .params(orderId, product.id(), product.name(), item.quantity(), product.price()).update();
            total = total.add(product.price().multiply(BigDecimal.valueOf(item.quantity())));
        }
        jdbc.sql("update orders set total = ? where id = ?").params(total, orderId).update();
        return get(userId, orderId);
    }

    Order updateStatus(long id, String status) {
        jdbc.sql("update orders set status = ? where id = ?").params(status, id).update();
        return jdbc.sql("select " + COLUMNS + " from orders where id = ?").param(id)
                .query(Order.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    void delete(long userId, long id) {
        int deleted = jdbc.sql("delete from orders where id = ? and user_id = ?").params(id, userId).update();
        if (deleted == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    /**
     * Le serveur decide seul de la remise : commande du client, non payee, sans remise deja appliquee,
     * et pourcentage lu en base a partir d'un code valide.
     */
    Order applyPromoCode(long userId, long orderId, String code) {
        Order order = get(userId, orderId);
        int percent = jdbc.sql("select percent from promo_codes where code = ?").param(code)
                .query(Integer.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
        BigDecimal total = order.total().multiply(BigDecimal.valueOf(100L - percent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        int updated = jdbc.sql("""
                        update orders set total = ?, discount_percent = ?
                        where id = ? and user_id = ? and status = 'NEW' and discount_percent = 0""")
                .params(total, percent, orderId, userId).update();
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        return get(userId, orderId);
    }
}
