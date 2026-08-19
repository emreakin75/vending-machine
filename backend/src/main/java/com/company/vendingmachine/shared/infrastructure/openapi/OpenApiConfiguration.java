package com.company.vendingmachine.shared.infrastructure.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfiguration {

    @Bean
    OpenAPI vendingMachineOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Vending Machine API")
                        .version("v1")
                        .description("Customer vending flows and operational inventory endpoints. "
                                + "Use the seeded machine identifier `VM-001` for the Swagger happy path.")
                        .contact(new Contact().name("Vending Machine Team"))
                        .license(new License().name("Case study use")))
                .servers(List.of(new Server().url("http://localhost:8080").description("Local backend")))
                .tags(List.of(
                        new Tag().name("Vending Machines").description("Machine and product discovery"),
                        new Tag().name("Transactions").description("Customer purchase transaction lifecycle"),
                        new Tag().name("Admin").description("Inventory, product, purchase, and outbox operations")));
    }
}
