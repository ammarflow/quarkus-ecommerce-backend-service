# Distributed E-Commerce System

This distributed e-commerce system consists of 5 main components:

- A **frontend** that is used as the interface for the end user (http://localhost:8080)
- An **aggregation-service** that that aggregates data from the various services for the frontend (http://localhost:3001)
- An **authentication-service** that is used to authenticate and authorize users
- A **product-data-service** that is used to provide product data to the frontend
- A **checkout-service** that takes the cart data from the frontend and converts it to an order
- An **order-service** that consumes orders from the checkout-service published via message.

Those services are backed by a relational database (PostgreSQL) and a messaging system (Kafka) which
are started using docker compose using the ./docker/docker-compose.yml file.