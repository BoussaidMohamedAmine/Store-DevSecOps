package ma.enset.shop;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ProductService {

    public record Product(long id, String name, String description, BigDecimal price, int stock) {}

    public record Review(String username, String comment) {}

    private final JdbcClient jdbc;

    ProductService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Product> search(String text) {
        return jdbc.sql("""
                        select * from products
                        where lower(name) like :text or lower(description) like :text
                        order by id""")
                .param("text", "%" + text.toLowerCase() + "%")
                .query(Product.class).list();
    }

    Product get(long id) {
        return jdbc.sql("select * from products where id = ?").param(id)
                .query(Product.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    Product create(String name, String description, BigDecimal price, int stock) {
        var key = new GeneratedKeyHolder();
        jdbc.sql("insert into products(name, description, price, stock) values (?, ?, ?, ?)")
                .params(name, description, price, stock).update(key, "id");
        return get(key.getKeyAs(Long.class));
    }

    Product update(long id, String name, String description, BigDecimal price, int stock) {
        jdbc.sql("update products set name = ?, description = ?, price = ?, stock = ? where id = ?")
                .params(name, description, price, stock, id).update();
        return get(id);
    }

    void delete(long id) {
        jdbc.sql("delete from products where id = ?").param(id).update();
    }

    List<Review> reviews(long productId) {
        return jdbc.sql("select username, comment from reviews where product_id = ? order by id")
                .param(productId).query(Review.class).list();
    }

    void addReview(long productId, String username, String comment) {
        get(productId);
        jdbc.sql("insert into reviews(product_id, username, comment) values (?, ?, ?)")
                .params(productId, username, comment).update();
    }
}
