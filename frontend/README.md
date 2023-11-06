# E-Commerce Frontend for the Distributed E-Commerce

This frontend code is based on [this SitePoint tutorial](https://www.sitepoint.com/how-to-create-an-ecommerce-site-with-react/) on creating a basic ecommerce site with React, using React Context for state management, and adding a basic method for handling authentication and cart management.

# Building the frontend application (from root folder)

    mvnw -f ./frontend/pom.xml clean verify

# Starting the required services

The frontend needs the [aggregation-service](../aggregation-service/README.md) and the  [authentication-service](../authentication-service/README.md) components to run. 

# Starting the frontend application (from root folder)

    mvnw -f ./frontend/pom.xml quarkus:dev

# Restart - Hint if Port 3000 is still used 

    Something is already running on port 3000.

In case you try to restart the frontend application using the mvn quarkus:dev command and you get the error that port 3000 is still used, you should go to the task manager and kill all "Node.js" or "node.exe" processes that are still running and then start the frontend application as outlined above.

The node.js processes started by the Frontend applications are usually stopped automatically if you stop the quarkus:dev
process in the command windows by pressing "CTRL+C". Sending "CTRL+C" initiates a regular shutdown of the Frontend app. 
Only when killing the quarkus:dev process (e.g., when starting and stopping from within IntelliJ) the node.js processes 
stay active in the background.

# Order History View

Please note that the order history view is only updated during login or page refresh. So in case you want to see
the latest orders in this view you need to refresh the orders view in the browser.



