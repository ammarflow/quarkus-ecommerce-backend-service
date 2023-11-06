# Checkout Service for the Distributed E-Commerce Project

This service receives the shopping card of the user, reserves the product data in the product service and
sends an order via messaging to the order service

# Building the service (from root folder)

    mvnw -f ./checkout-service/pom.xml clean verify

# Starting the required services

Please make sure that you have started the Kafka server using docker compose as outlined in the [README.md](../README.md)
before you start the checkout service.

# Starting the service (from root folder)

    mvnw -f ./checkout-service/pom.xml quarkus:dev



