# E-Commerce Frontend for the Distributed E-Commerce

This frontend code is based on [this SitePoint tutorial](https://www.sitepoint.com/how-to-create-an-ecommerce-site-with-react/) on creating a basic ecommerce site with React, using React Context for state management, and adding a basic method for handling authentication and cart management.

# Building the frontend application

    mvn clean verify

# Starting the "fake" Backend

The frontend needs the aggregation service to run. 

This services the data (products and users) from ./src/backend/db.json.

This backend needs to be replaced by your own services.

# Starting the frontend application

    mvn quarkus:dev



