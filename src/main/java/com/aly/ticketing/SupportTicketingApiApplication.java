package com.aly.ticketing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Application entry point.
 *
 * <p>{@code @SpringBootApplication} is a shortcut for three annotations:
 * <ul>
 *   <li>{@code @Configuration} — this class may declare beans.</li>
 *   <li>{@code @EnableAutoConfiguration} — Spring inspects the classpath and configures
 *       sensible defaults (an embedded Tomcat because spring-boot-starter-web is present,
 *       a Hibernate session factory because spring-boot-starter-data-jpa is present, ...).</li>
 *   <li>{@code @ComponentScan} — scan this package and every sub-package for components
 *       so they can be registered in the application context.</li>
 * </ul>
 */
@SpringBootApplication
public class SupportTicketingApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(SupportTicketingApiApplication.class, args);
    }
}
