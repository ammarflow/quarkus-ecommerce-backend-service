# Distributed E-Commerce System

This distributed e-commerce system consists of the following main components:

- A [frontend](frontend/README.md) that is used as the interface for the end user (http://localhost:3000 - the service
  also opens port 8080 but it is not used)
- An [aggregation-service](aggregation-service/README.md) that that aggregates data from the various services for the
  frontend (http://localhost:3001)
- An [authentication-service](authentication-service/README.md) that is used to authenticate and authorize
  users (http://localhost:8081)
- A [product-service](product-service/README.md) that is used to provide product data to the
  frontend (http://localhost:8082)
- A [checkout-service](checkout-service/README.md) that receives the cart data from the frontend and converts it to an
  order (http://localhost:8083)
- An [order-service](order-service/README.md) that consumes orders from the checkout-service published via
  message. (http://localhost:8084)

Those services are backed by a relational database (H2) and a messaging system (Kafka). Whereas the H2 database is
started automatically along with the order and product services, the Kafka needs to be started using docker compose
using the ./docker/docker-compose.yml file using the following command from the root directory of this project (you need
docker for this to work, installation instructions can be found here: https://www.docker.com/products/docker-desktop/):

    docker compose -f ./docker/docker-compose.yml up -d

Similarly the docker containers can be stopped like this:

    docker compose -f ./docker/docker-compose.yml down

Initially, only the [frontend](frontend/README.md), [aggregation-service](aggregation-service/README.md)
and [authentication-service](authentication-service/README.md) are interacting with each other and need to be started to
execute the application. Over time, due to the required adjustments, all services need to be started to run the system.

# Using Maven-Wrapper (mvnw)

For building and running the services, we are using a so-called maven wrapper (mvnw). The benefit of using the maven
wrapper is that everyone is using the same maven version (defined in (.mvn/wrapper/maven-wrapper.properties)).
Furthermore,
maven is downloaded and installed automatically without any manual activity. In order for the maven wrapper to work,
it is necessary to use the mvnw (Linux/MacOS) or mvnw.cmd (Windows) scripts provided in the root folder of the project.
Therefore, all commands in the README.md files of the individual projects are specified relative to the root folder
using those mvnw scripts.

Damit der Maven-Wrapper funktioniert, muss die Umgebungsvariable JAVA_HOME gesetzt sein. Dies können Sie direkt vor der Ausführung auf der Kommandozeile machen, Windows:

        set JAVA_HOME=<JDK17-Directory> 
        (e.g. set JAVA_HOME=C:\dako\jdk-17.0.9+9)

Linux / MacOS:

        export JAVA_HOME=<JDK17-Directory>
        (e.g. export JAVA_HOME=/dako/jdk-17.0.9+9)

# Linting of the Open API Specifications

In order to interact between the synchronous REST-based services, the interfaces definitions are described using Open
API specifications in each project (https://swagger.io/specification/). Based on these specifications the interfaces of
the services are generated as well as the clients to access these services.

In order to ensure that you follow best practices during the interface design, all open api specifications are being
validated (linted) during the build. The validation rules are based on the rules specified by Zalando
here: https://opensource.zalando.com/restful-api-guidelines/#. You need to make sure to follow all "MUST" rules
otherwise the build will fail and you cannot complete the assignment. 