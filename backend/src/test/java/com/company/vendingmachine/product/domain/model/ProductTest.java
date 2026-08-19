package com.company.vendingmachine.product.domain.model;

import com.company.vendingmachine.shared.domain.model.Money;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductTest {

    private static final ProductId PRODUCT_ID = ProductId.of("c01d9a21-7f03-44bd-a20a-7900ce10c244");

    @Test
    void createsActiveProduct() {
        Product product = Product.create(PRODUCT_ID, "Coke", Money.of(35));

        assertThat(product.id()).isEqualTo(PRODUCT_ID);
        assertThat(product.name()).isEqualTo("Coke");
        assertThat(product.price()).isEqualTo(Money.of(35));
        assertThat(product.isActive()).isTrue();
    }

    @Test
    void normalizesAndChangesName() {
        Product product = Product.create(PRODUCT_ID, "  Coke  ", Money.of(35));

        product.rename("  Cola  ");

        assertThat(product.name()).isEqualTo("Cola");
    }

    @Test
    void rejectsBlankNameWithoutChangingExistingName() {
        Product product = Product.create(PRODUCT_ID, "Coke", Money.of(35));

        assertThatThrownBy(() -> product.rename("  "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Product name cannot be blank");
        assertThat(product.name()).isEqualTo("Coke");
    }

    @Test
    void changesPrice() {
        Product product = Product.create(PRODUCT_ID, "Coke", Money.of(35));

        product.changePrice(Money.of(40));

        assertThat(product.price()).isEqualTo(Money.of(40));
    }

    @Test
    void rejectsZeroPriceWithoutChangingExistingPrice() {
        Product product = Product.create(PRODUCT_ID, "Coke", Money.of(35));

        assertThatThrownBy(() -> product.changePrice(Money.of(0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Product price must be positive");
        assertThat(product.price()).isEqualTo(Money.of(35));
    }

    @Test
    void controlsAvailabilityThroughActivationState() {
        Product product = Product.create(PRODUCT_ID, "Coke", Money.of(35));

        product.deactivate();
        assertThat(product.isActive()).isFalse();

        product.activate();
        assertThat(product.isActive()).isTrue();
    }

    @Test
    void entityEqualityUsesProductIdentity() {
        Product first = Product.create(PRODUCT_ID, "Coke", Money.of(35));
        Product second = Product.create(PRODUCT_ID, "Updated Coke", Money.of(40));

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
    }
}
