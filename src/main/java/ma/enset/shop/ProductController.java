package ma.enset.shop;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/** FAILLE (autorisation) : creer, modifier et supprimer un produit n'exige pas le role ADMIN. */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private static final String CATEGORIES = "informatique|telephonie|mode|maison|sport|beaute|loisirs";

    record ProductRequest(@NotBlank @Size(max = 100) String name,
                          @NotBlank @Size(max = 500) String description,
                          @NotBlank @Pattern(regexp = CATEGORIES) String category,
                          @NotBlank @Pattern(regexp = "[a-z0-9-]{1,40}") String image,
                          @NotNull @DecimalMin("0.01") BigDecimal price,
                          @DecimalMin("0.01") BigDecimal oldPrice,
                          @PositiveOrZero int stock) {}

    record ReviewRequest(@Min(1) @Max(5) int rating, @NotBlank @Size(max = 500) String comment) {}

    private final ProductService products;

    ProductController(ProductService products) {
        this.products = products;
    }

    @GetMapping
    List<ProductService.Product> list(@RequestParam(defaultValue = "") String search,
                                      @RequestParam(defaultValue = "") String category) {
        return products.search(search, category);
    }

    @GetMapping("/{id}")
    ProductService.Product get(@PathVariable long id) {
        return products.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ProductService.Product create(@Valid @RequestBody ProductRequest r) {
        return products.create(r);
    }

    @PutMapping("/{id}")
    ProductService.Product update(@PathVariable long id, @Valid @RequestBody ProductRequest r) {
        return products.update(id, r);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        products.delete(id);
    }

    @GetMapping("/{id}/reviews")
    List<ProductService.Review> reviews(@PathVariable long id) {
        return products.reviews(id);
    }

    @PostMapping("/{id}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    void addReview(@PathVariable long id, @Valid @RequestBody ReviewRequest r) {
        products.addReview(id, CurrentUser.get().username(), r.rating(), r.comment());
    }
}
