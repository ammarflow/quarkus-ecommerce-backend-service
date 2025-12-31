# Payment Service for the Distributed E-Commerce Project

This service handles payments for the webshop.

# Building the service (from root folder)

    mvnw -f ./order-service/pom.xml clean verify

# Starting the required services

Please make sure that you have started the Keycloak using podman compose as outlined in the [README.md](../README.md)
before you start the payment service.

# Starting the service (from root folder)

    mvnw -f ./payment-service/pom.xml quarkus:dev

# Persisting data

As the payment service should manage payments for logged-in users, it makes sense to persist them in a database. This
service therefore contains an in-memory database called "H2" (http://h2database.com/html/main.html) which can be used
for this purpose and is started automatically when the service starts, examples on how to store, delete and query data
from this database can be found in the following code locations:

    edu.hm.dako.ecommerce.persistence.DBService (service that interacts with the database)
    edu.hm.dako.ecommerce.persistence.TransactionEntity (data that is being stored in the database)
    edu.hm.dako.ecommerce.PaymentService.handlePersistenceIfRequired (example on how to use the TestEntity and DBService)

# Registering Webhook for Keycloak Registrations

Each newly registered webshop user should get some credits in order to be able to spend them at the shop.

In order to be notified about new user registrations, please use the two requests below to register the payment service
at the Keycloak server.

The payment service tries to do this automatically during startup (
edu.hm.dako.ecommerce.keycloak.KeycloakWebhookRegistration.registerPaymentService), but in case it fails, you can use
the following commands to register the webhook manually.

Get Admin token:

    curl --request POST \
        --url http://localhost:18180/realms/master/protocol/openid-connect/token \
        --header 'Content-Type: application/x-www-form-urlencoded' \
        --data grant_type=password \
        --data username=admin \
        --data password=admin \
        --data client_id=admin-cli

Register Payment Webhook Endpoint:

    curl --request POST \
        --url http://localhost:18180/realms/dako/webhooks \
        --header 'Authorization: Bearer <REPLACE_WITH_ADMIN_TOKEN>' \
        --header 'Content-Type: application/json' \
        --data '{
        "enabled": true,
        "url": "http://host.docker.internal:8081/keycloak-webhooks",
        "secret": "paymentwebhook",
        "realm": "dako",
        "eventTypes": [
        "access.REGISTER"
        ]
        }'

> **Important for Windows Users with podman on WSL:**
> In case the webhook is not triggered from Keycloak to the payment service, please have a look at the
> ./container/compose.yaml and add the following configuration to the keycloak service:
>
> > extra_hosts:
> >
> >     - "host.docker.internal:${HOST_IP}" 
>
> In order for this config to work, you now need to set the HOST_IP environment variable to the IP address of your
> Windows host, this is done automatically, if you run the following powershell (ps) script to start the containers:
> > ./container/run-containers.ps1