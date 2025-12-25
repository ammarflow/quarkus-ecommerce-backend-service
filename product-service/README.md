# Product Service for the Distributed E-Commerce Project

This service provides product data for the frontend and is called by the checkout service to reduce the stock of the
products.

# Building the service (from root folder)

    mvnw -f ./product-service/pom.xml clean verify

# Starting the service (from root folder)

    mvnw -f ./product-service/pom.xml quarkus:dev

# Persisting data

As the product service should store new products arriving created via the frontend from an admin user and serve all
available products (including the stock / availability) to the frontend, it makes sense to persist the products in a
database. This service therefore contains an in-memory database called "H2" (http://h2database.com/html/main.html) which
can be used for this purpose and is started automatically when the service starts, examples on how to store, delete and
query data from this database can be found in the following code locations:

    persistence.DBService (service that interacts with the database)
    edu.hm.dako.ecommerce.BasketEntity (data that is being stored in the database)
    edu.hm.dako.ecommerce.persistence.DBService (service that interacts with the database)
    edu.hm.dako.ecommerce.persistence.BasketEntity (data that is being stored in the database)
    edu.hm.dako.ecommerce.ProductService.handlePersistenceIfRequired (example on how to use the TestEntity and DBService)

