# Distributed E-Commerce System

This distributed e-commerce system consists of 5 main components:

- A [frontend](frontend/README.md) that is used as the interface for the end user (http://localhost:8080)
- An [aggregation-service](aggregation-service/README.md) that that aggregates data from the various services for the frontend (http://localhost:3001)
- An [authentication-service](authentication-service/README.md) that is used to authenticate and authorize users (http://localhost:8081)
- A [product-service](product-service/README.md) that is used to provide product data to the frontend (http://localhost:8082)
- A [checkout-service](checkout-service/README.md) that receives the cart data from the frontend and converts it to an order (http://localhost:8083)
- An [order-service](order-service/README.md) that consumes orders from the checkout-service published via message. (http://localhost:8084)

Those services are backed by a relational database (PostgreSQL) and a messaging system (Kafka) which
are started using docker compose using the ./docker/docker-compose.yml file.

Initially, only the [frontend](frontend/README.md), [aggregation-service](aggregation-service/README.md) and [authentication-service](authentication-service/README.md) are interacting with each other and need to be started to execute the application. Over time, due to the required adjustments, all services need to be started to run the system.  