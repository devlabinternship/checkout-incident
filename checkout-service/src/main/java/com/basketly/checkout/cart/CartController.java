package com.basketly.checkout.cart;

import java.util.UUID;

import com.basketly.checkout.cart.CartModels.Cart;
import com.basketly.checkout.cart.CartModels.NewCart;
import com.basketly.checkout.cart.CartModels.NewItem;
import com.basketly.checkout.common.NotFoundException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/carts")
public class CartController {

    private final CartRepository carts;

    public CartController(CartRepository carts) {
        this.carts = carts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Cart create(@Valid @RequestBody NewCart body) {
        return get(carts.create(body.customerEmail()));
    }

    @PostMapping("/{id}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public Cart addItem(@PathVariable UUID id, @Valid @RequestBody NewItem body) {
        get(id);
        if (carts.priceOf(body.sku()).isEmpty()) {
            throw new IllegalArgumentException("Unknown SKU " + body.sku());
        }
        carts.addItem(id, body.sku(), body.quantity());
        return get(id);
    }

    @GetMapping("/{id}")
    public Cart get(@PathVariable UUID id) {
        return carts.find(id).orElseThrow(() -> new NotFoundException("Cart " + id + " not found"));
    }
}
