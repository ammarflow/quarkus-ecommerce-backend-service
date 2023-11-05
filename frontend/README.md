# E-Commerce Frontend for the Distributed E-Commerce

This frontend code is based on [this SitePoint tutorial](https://www.sitepoint.com/how-to-create-an-ecommerce-site-with-react/) on creating a basic ecommerce site with React, using React Context for state management, and adding a basic method for handling authentication and cart management.

# Building the frontend application

    mvn clean verify

# Starting the required services

The frontend needs the [aggregation-service](../aggregation-service/README.md) and the  [authentication-service](../authentication-service/README.md) components to run. 

# Starting the frontend application

    mvn quarkus:dev

# Restart - Hint if Port 3000 is still used

    Something is already running on port 3000.

In case you try to restart the frontend application using the mvn quarkus:dev command and you get the error that port 3000 is still used, you should go to the task manager and kill all "Node.js" or "node.exe" processes that are still running and then start the frontend application as outlined above.

# Order History View

Please note that the order history view is only updated during login or page refresh. So in case you want to see
the latest orders in this view you need to refresh the orders view in the browser.



