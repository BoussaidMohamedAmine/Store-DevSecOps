package ma.enset.shop;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

@Service
public class ProductService {

    /** rating est la moyenne des avis, null s'il n'y en a pas. oldPrice est null hors promotion. */
    public record Product(long id, String name, String description, String category, String image, BigDecimal price,
                          BigDecimal oldPrice, int stock, Double rating, int reviewCount) {}

    public record Review(String username, int rating, String comment) {}

    private static final String SELECT = """
            select p.*,
                   (select avg(cast(r.rating as double precision)) from reviews r where r.product_id = p.id) as rating,
                   (select count(*) from reviews r where r.product_id = p.id) as review_count
            from products p where 1 = 1""";

    private final JdbcClient jdbc;

    ProductService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Chaque mot doit etre present, sans tenir compte des accents, des majuscules ni du pluriel. */
    List<Product> search(String text, String category) {
        var sql = new StringBuilder(SELECT);
        List<Object> params = new ArrayList<>();
        if (!category.isBlank()) {
            sql.append(" and category = ?");
            params.add(category);
        }
        for (String word : normalize(text).split(" ")) {
            sql.append(" and search_text like ?");
            params.add("%" + (word.length() > 3 ? word.replaceAll("[sx]$", "") : word) + "%");
        }
        return jdbc.sql(sql.append(" order by id").toString()).params(params).query(Product.class).list();
    }

    Product get(long id) {
        return jdbc.sql(SELECT + " and id = ?").param(id)
                .query(Product.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    Product create(ProductController.ProductRequest r) {
        var key = new GeneratedKeyHolder();
        jdbc.sql("""
                        insert into products(name, description, category, image, price, old_price, stock, search_text)
                        values (?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(r.name(), r.description(), r.category(), r.image(), r.price(), r.oldPrice(), r.stock(),
                        normalize(r.name() + " " + r.description())).update(key, "id");
        return get(key.getKeyAs(Long.class));
    }

    Product update(long id, ProductController.ProductRequest r) {
        jdbc.sql("""
                        update products set name = ?, description = ?, category = ?, image = ?, price = ?,
                               old_price = ?, stock = ?, search_text = ? where id = ?""")
                .params(r.name(), r.description(), r.category(), r.image(), r.price(), r.oldPrice(), r.stock(),
                        normalize(r.name() + " " + r.description()), id).update();
        return get(id);
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase().replaceAll("[^a-z0-9]+", " ").strip();
    }

    void delete(long id) {
        jdbc.sql("delete from products where id = ?").param(id).update();
    }

    List<Review> reviews(long productId) {
        return jdbc.sql("select username, rating, comment from reviews where product_id = ? order by id desc")
                .param(productId).query(Review.class).list();
    }

    void addReview(long productId, String username, int rating, String comment) {
        get(productId);
        jdbc.sql("insert into reviews(product_id, username, rating, comment) values (?, ?, ?, ?)")
                .params(productId, username, rating, comment).update();
    }
}
