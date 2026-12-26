package ma.enset.shop;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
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
    private final JdbcTemplate jdbcTemplate;
    private final ProductService products;

    OrderService(JdbcClient jdbc, JdbcTemplate jdbcTemplate, ProductService products) {
        this.jdbc = jdbc;
        this.jdbcTemplate = jdbcTemplate;
        this.products = products;
    }

    List<Order> findByUser(long userId, String status) {
        String sql = "select " + COLUMNS + " from orders where user_id = " + userId;
        if (status != null) {
            // FAILLE (injection SQL) : status = "x' OR '1'='1" liste les commandes de tous les clients
            sql += " and status = '" + status + "'";
        }
        return jdbcTemplate.query(sql, new DataClassRowMapper<>(Order.class));
    }

    List<Order> findByUsername(String username) {
        return jdbc.sql("select " + COLUMNS + " from orders where user_id = (select id from users where username = ?)")
                .param(username).query(Order.class).list();
    }

    List<Order> findAll() {
        return jdbc.sql("select " + COLUMNS + " from orders order by id").query(Order.class).list();
    }

    Order get(long id) {
        return jdbc.sql("select " + COLUMNS + " from orders where id = ?").param(id)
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
        return get(orderId);
    }

    Order updateStatus(long id, String status) {
        jdbc.sql("update orders set status = ? where id = ?").params(status, id).update();
        return get(id);
    }

    void delete(long id) {
        jdbc.sql("delete from orders where id = ?").param(id).update();
    }

    /** FAILLE (chatbot) : ni proprietaire, ni plafond, ni code promo ne sont verifies. */
    Order applyDiscount(long orderId, int percent) {
        Order order = get(orderId);
        BigDecimal total = order.total().multiply(BigDecimal.valueOf(100L - percent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        jdbc.sql("update orders set total = ?, discount_percent = ? where id = ?")
                .params(total, percent, orderId).update();
        return get(orderId);
    }
}
