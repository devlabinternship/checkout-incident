package com.basketly.checkout.cart;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.basketly.checkout.cart.CartModels.Cart;
import com.basketly.checkout.cart.CartModels.CartLine;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CartRepository {

    private final JdbcTemplate jdbc;

    public CartRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public UUID create(String customerEmail) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO carts (id, customer_email) VALUES (?, ?)", id, customerEmail);
        return id;
    }

    public Optional<Cart> find(UUID id) {
        List<String> email = jdbc.queryForList("SELECT customer_email FROM carts WHERE id = ?", String.class, id);
        if (email.isEmpty()) {
            return Optional.empty();
        }
        List<CartLine> lines = jdbc.query("""
                SELECT ci.sku, p.name, ci.quantity, p.price
                  FROM cart_items ci
                  JOIN products p ON p.sku = ci.sku
                 WHERE ci.cart_id = ?
                 ORDER BY ci.id
                """, (rs, i) -> new CartLine(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getBigDecimal(4)), id);
        return Optional.of(new Cart(id, email.get(0), lines));
    }

    public Optional<BigDecimal> priceOf(String sku) {
        return jdbc.queryForList("SELECT price FROM products WHERE sku = ?", BigDecimal.class, sku).stream().findFirst();
    }

    public void addItem(UUID cartId, String sku, int quantity) {
        jdbc.update("INSERT INTO cart_items (cart_id, sku, quantity) VALUES (?, ?, ?)", cartId, sku, quantity);
    }
}
