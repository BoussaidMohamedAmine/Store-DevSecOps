package ma.enset.shop;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Comptes et donnees fictifs, crees uniquement avec le profil "demo". */
@Component
@Profile("demo")
public class DemoData implements CommandLineRunner {

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;

    DemoData(JdbcClient jdbc, PasswordEncoder passwords) {
        this.jdbc = jdbc;
        this.passwords = passwords;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (jdbc.sql("select count(*) from users").query(Long.class).single() > 0) {
            return;
        }
        user("admin", "admin-demo-2026", "ADMIN");
        user("alice", "alice-demo-2026", "CUSTOMER");
        user("bob", "bob-demo-2026", "CUSTOMER");

        product("Ordinateur portable", "Portable 15 pouces, 16 Go de RAM", "8500.00", 10);
        product("Casque audio", "Casque sans fil a reduction de bruit", "1200.00", 25);
        product("Clavier mecanique", "Clavier retroeclaire", "650.00", 40);

        jdbc.sql("insert into reviews(product_id, username, comment) values (2, 'alice', 'Tres bon son, je recommande.')").update();
        jdbc.sql("insert into promo_codes(code, percent) values ('BIENVENUE10', 10), ('VIP50', 50)").update();

        order("alice", 1, "Ordinateur portable", "8500.00", "PAID", "12 rue des Fleurs, Casablanca");
        order("alice", 2, "Casque audio", "1200.00", "PAID", "12 rue des Fleurs, Casablanca");
        order("bob", 3, "Clavier mecanique", "650.00", "NEW", "5 avenue Hassan II, Mohammedia");
    }

    private void user(String username, String password, String role) {
        jdbc.sql("insert into users(username, password, role) values (?, ?, ?)")
                .params(username, passwords.encode(password), role).update();
    }

    private void product(String name, String description, String price, int stock) {
        jdbc.sql("insert into products(name, description, price, stock) values (?, ?, cast(? as numeric), ?)")
                .params(name, description, price, stock).update();
    }

    private void order(String username, long productId, String productName, String price, String status,
                       String address) {
        jdbc.sql("""
                        insert into orders(user_id, status, total, shipping_address)
                        values ((select id from users where username = ?), ?, cast(? as numeric), ?)""")
                .params(username, status, price, address).update();
        jdbc.sql("""
                        insert into order_items(order_id, product_id, product_name, quantity, unit_price)
                        values ((select max(id) from orders), ?, ?, 1, cast(? as numeric))""")
                .params(productId, productName, price).update();
    }
}
