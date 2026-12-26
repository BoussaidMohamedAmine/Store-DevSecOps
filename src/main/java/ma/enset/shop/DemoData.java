package ma.enset.shop;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/** Comptes, catalogue et avis fictifs, crees uniquement avec le profil "demo". */
@Component
@Profile("demo")
public class DemoData implements CommandLineRunner {

    /** nom | categorie | image | prix | ancien prix | stock | description */
    private static final String CATALOGUE = """
            Ordinateur portable 15" 16 Go|informatique|ordinateur|8500|9900|10|Écran Full HD 15 pouces, 16 Go de RAM et SSD 512 Go. Idéal pour les études et le travail.
            Casque audio|telephonie|casque|1200|1590|25|Sans fil, avec réduction de bruit active et 30 heures d'autonomie.
            Clavier mécanique|informatique|clavier|650||40|Rétroéclairé, touches silencieuses et repose-poignets amovible.
            Smartphone 6,5" 128 Go|telephonie|smartphone|2790|3290|30|Double SIM, triple appareil photo et charge rapide 33 W.
            Souris sans fil|informatique|souris|149|199|80|Capteur précis de 1600 dpi, récepteur USB et pile incluse.
            Écran PC 24" Full HD|informatique|ecran|1490|1790|15|Dalle IPS 75 Hz, entrées HDMI et DisplayPort, pied réglable.
            Imprimante multifonction|informatique|imprimante|1190||12|Impression, copie et numérisation, connexion Wi-Fi.
            Télévision rétro 32"|telephonie|television|2190|2590|8|Dalle HD dans un boîtier au style vintage, deux entrées HDMI.
            Radio portable|telephonie|radio|320||22|FM et Bluetooth, batterie de 12 heures et poignée de transport.
            Montre bracelet bleu|mode|montre|450|590|35|Mouvement à quartz, étanche à 50 mètres, bracelet en silicone.
            Batterie externe 20 000 mAh|telephonie|batterie|249|329|60|Deux ports USB-C, recharge un téléphone jusqu'à quatre fois.
            Appareil photo compact|telephonie|appareil-photo|3490||9|Capteur 20 mégapixels, zoom optique 5x et vidéo 4K.
            Manette de jeu sans fil|loisirs|manette|490|590|28|Vibrations, prise audio et 20 heures d'autonomie. Compatible PC.
            T-shirt en coton|mode|tshirt|99|149|120|Coton 180 g, coupe droite, lavable à 40 °C.
            Jean coupe droite|mode|jean|299||70|Denim légèrement extensible, cinq poches.
            Robe d'été|mode|robe|349|449|40|Tissu léger et fluide, ceinture à la taille.
            Baskets de course|mode|baskets|599|799|45|Semelle amortissante et tige respirante.
            Sac à main|mode|sac-a-main|420||26|Similicuir, deux compartiments et poche zippée.
            Sac à dos 25 L|mode|sac-a-dos|279|349|50|Compartiment rembourré pour ordinateur de 15 pouces.
            Lunettes de soleil|mode|lunettes|189||65|Verres polarisés, protection UV400 et étui rigide.
            Chaise en bois|maison|chaise|390||32|Hêtre massif, assise confortable, montage en dix minutes.
            Théière émaillée 1,2 L|maison|theiere|229|289|38|Acier émaillé, filtre amovible, adaptée à tous les feux.
            Poêle antiadhésive 28 cm|maison|poele|259|320|44|Revêtement sans PFOA, compatible induction.
            Couteau de chef 20 cm|maison|couteau|179||36|Lame en acier inoxydable et manche ergonomique.
            Plante verte en pot|maison|plante|129||18|Facile d'entretien, pot en terre cuite inclus.
            Ampoules LED, lot de 4|maison|ampoule|79|110|150|Lumière chaude 9 W, équivalent 60 W, culot E27.
            Ballon de football|sport|ballon-foot|159|199|75|Taille 5, coutures renforcées, pour terrain sec ou synthétique.
            Ballon de basket|sport|ballon-basket|189||48|Taille 7, bonne adhérence en intérieur et en extérieur.
            Raquette de tennis|sport|raquette|690|850|14|Cadre en graphite de 285 g, housse et balle incluses.
            Vélo de ville 26"|sport|velo|2490||6|Six vitesses, cadre acier, garde-boue et porte-bagages.
            Gants de boxe|sport|boxe|329|399|21|Mousse triple densité, fermeture velcro, 12 oz.
            Rouge à lèvres mat|beaute|rouge-a-levres|89|120|90|Tenue longue durée, enrichi à l'huile d'argan.
            Lait hydratant 400 ml|beaute|lait|69||110|Pour peaux sèches, à la fleur d'oranger, flacon pompe.
            Savon artisanal|beaute|savon|35||140|Huile d'olive et eau de rose, fabriqué à froid.
            Livres de poche, lot de 3|loisirs|livres|149|180|55|Trois romans classiques en français, texte intégral.
            Guitare électrique|loisirs|guitare|1890|2290|7|Corps en tilleul, trois micros, câble et housse inclus.
            Ours en peluche 40 cm|loisirs|ours|139||42|Très doux, lavable en machine, dès la naissance.
            Valise cabine|loisirs|valise|549|699|24|Coque rigide, quatre roues pivotantes et serrure à code.
            """;

    private static final String[] AUTHORS = {"yasmine", "omar", "salma", "karim", "imane", "hamza", "nadia"};

    /** note | commentaire, assez generaux pour convenir a tous les produits */
    private static final String[] REVIEWS = {
            "5|Conforme à la description, je recommande.",
            "4|Bon rapport qualité-prix.",
            "5|Très satisfaite, la qualité est au rendez-vous.",
            "3|Correct, mais l'emballage était abîmé.",
            "4|Je l'utilise depuis un mois, rien à redire.",
            "5|Exactement ce que je cherchais.",
            "2|Un peu déçu par les finitions.",
            "4|Bien, livré en trois jours."};

    private final JdbcClient jdbc;
    private final ProductService products;
    private final PasswordEncoder passwords;

    DemoData(JdbcClient jdbc, ProductService products, PasswordEncoder passwords) {
        this.jdbc = jdbc;
        this.products = products;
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

        CATALOGUE.lines().forEach(this::product);
        products.addReview(2, "alice", 5, "Très bon son, je recommande.");
        jdbc.sql("insert into promo_codes(code, percent) values ('BIENVENUE10', 10), ('VIP50', 50)").update();

        order("alice", 1, "PAID", "12 rue des Fleurs, Casablanca");
        order("alice", 2, "PAID", "12 rue des Fleurs, Casablanca");
        order("bob", 3, "NEW", "5 avenue Hassan II, Mohammedia");
    }

    private void user(String username, String password, String role) {
        jdbc.sql("insert into users(username, password, role) values (?, ?, ?)")
                .params(username, passwords.encode(password), role).update();
    }

    private void product(String line) {
        String[] f = line.split("\\|");
        var oldPrice = f[4].isEmpty() ? null : new BigDecimal(f[4]);
        long id = products.create(new ProductController.ProductRequest(f[0], f[6], f[1], f[2],
                new BigDecimal(f[3]), oldPrice, Integer.parseInt(f[5]))).id();
        for (int i = 0; i < 1 + id % 4; i++) {
            String[] review = REVIEWS[(int) (id * 3 + i * 5) % REVIEWS.length].split("\\|");
            products.addReview(id, AUTHORS[(int) (id + i) % AUTHORS.length], Integer.parseInt(review[0]), review[1]);
        }
    }

    private void order(String username, long productId, String status, String address) {
        var product = products.get(productId);
        jdbc.sql("""
                        insert into orders(user_id, status, total, shipping_address)
                        values ((select id from users where username = ?), ?, ?, ?)""")
                .params(username, status, product.price(), address).update();
        jdbc.sql("""
                        insert into order_items(order_id, product_id, product_name, quantity, unit_price)
                        values ((select max(id) from orders), ?, ?, 1, ?)""")
                .params(productId, product.name(), product.price()).update();
    }
}
