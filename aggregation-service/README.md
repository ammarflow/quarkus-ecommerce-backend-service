# Aggregation Service for the Distributed E-Commerce Project

This service aggregates the data from the various services for the frontend.

# Starting the required services

The aggregation-service needs the  [authentication-service](../authentication-service/README.md) to run.

# Building the aggregation service (from root folder)

    mvnw -f ./aggregation-service/pom.xml clean verify

# Starting the aggregation service (from root folder)

    mvnw -f ./aggregation-service/pom.xml quarkus:dev



