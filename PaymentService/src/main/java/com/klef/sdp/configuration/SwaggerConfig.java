package com.klef.sdp.configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class SwaggerConfig {

	@Bean
	public OpenAPI paymentOpenAPI() {
		SecurityScheme bearer = new SecurityScheme()
				.type(SecurityScheme.Type.HTTP)
				.scheme("bearer")
				.bearerFormat("JWT")
				.in(SecurityScheme.In.HEADER)
				.name("Authorization");

		return new OpenAPI()
				.components(new Components().addSecuritySchemes("bearerAuth", bearer))
				.security(List.of(new SecurityRequirement().addList("bearerAuth")))
				.info(new Info()
						.title("Payment Service API")
						.version("1.0")
						.description("Process mock payments for RecurringFlex subscriptions. "
								+ "Get a JWT from User Service, then click Authorize and paste the token. "
								+ "Before saving, Payment verifies user and subscription exist. "
								+ "FORCE_FAILURE also calls Subscription cancel API. "
								+ "You can list all payments or get payments by SUCCESS or FAILED status."));
	}
}
