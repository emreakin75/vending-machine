package com.company.vendingmachine;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import static org.assertj.core.api.Assertions.assertThat;

class VendingMachineApplicationTest {

    @Test
    void declaresSpringBootApplicationEntryPoint() {
        assertThat(VendingMachineApplication.class).hasAnnotation(SpringBootApplication.class);
    }
}
