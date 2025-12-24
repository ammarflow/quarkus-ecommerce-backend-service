# Order Service for the Distributed E-Commerce Project

This service receives the order of the user from the checkout service via messing,
confirmes the product reservation data in the product service and
provides a list of historical orders to the frontend.

# Building the service (from root folder)

    mvnw -f ./order-service/pom.xml clean verify

# Starting the required services

Please make sure that you have started the Kafka server using docker compose as outlined in
the [README.md](../README.md)
before you start the order service.

# Starting the service (from root folder)

    mvnw -f ./order-service/pom.xml quarkus:dev

# Persisting data

As the order service should store new orders arriving via messaging from the checkout and serve all historical orders
for a given customer to the frontend, it makes sense to persist them in a database. This service therefore contains an
in-memory database called "H2" (http://h2database.com/html/main.html) which can be used for this purpose and is started
automatically when the service starts, examples on how to store, delete and query data from this database can be found
in the following code locations:

    edu.hm.dako.ecommerce.persistence.DBService (service that interacts with the database)
    edu.hm.dako.ecommerce.persistence.BasketEntity (data that is being stored in the database)
    persistence.DBService (service that interacts with the database)
    edu.hm.dako.ecommerce.BasketEntity (data that is being stored in the database)
    edu.hm.dako.ecommerce.OrderService.handlePersistenceIfRequired (example on how to use the TestEntity and DBService)


