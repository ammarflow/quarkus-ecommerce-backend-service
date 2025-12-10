package edu.hm.dako.ecommerce;

import edu.hm.dako.ProductServiceApi;
import edu.hm.dako.model.*;
import io.quarkus.scheduler.Scheduled;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * This class implements the REST endpoints described in the
 * src/main/resources/product-openapi.yaml Open API specification.
 */
@ApplicationScoped
@Transactional
public class ProductService implements ProductServiceApi {

    private static final Logger LOGGER = Logger.getLogger(ProductService.class.getName());
    private static final String BEARER_PREFIX = "Bearer ";

    private static final String ROLE_ADMIN = "webshopadmin";
    private static final String ROLE_CHECKOUT_SERVICE = "checkout-service";
    private static final String ROLE_ORDER_SERVICE = "order-service";

    @Inject
    private DBService dbService;

    @Inject
    private SecurityIdentity securityIdentity;

    @Inject
    private ProductMapper mapper;

    /**
     * Retrieves all available products.
     *
     * @param authorizationHeaderValue authorization header of the caller
     * @return list of products
     */
    @Override
    public ProductList getProducts(final String authorizationHeaderValue) {
        LOGGER.info("getProducts called");

        return performSafeDatabaseAction(() -> {
            List<ProductEntity> entities = dbService.getAllProducts();
            ProductList list = new ProductList();
            list.setItems(entities.stream().map(mapper::mapProductEntityToProduct).collect(Collectors.toList()));
            return list;
        }, "Failed to read products from database");
    }

    /**
     * Creates a new product (Admin only).
     *
     * @param product               payload for the new product
     * @param authorizationHeaderValue authorization header of the caller
     * @return the created product
     */
    @Override
    public Product addProduct(final Product product, final String authorizationHeaderValue) {
        LOGGER.info("addProduct called");

        validateToken(authorizationHeaderValue);

        if (!verifyThatUserIsInRole(ROLE_ADMIN)) {
            throwProblem(Response.Status.FORBIDDEN, "Forbidden", "User requires admin permissions");
        }

        validateProductPayload(product);

        ProductEntity entity = createProductEntity(product);

        performSafeDatabaseAction(() -> {
            dbService.persist(entity);
            return null;
        }, "Failed to persist new product");

        LOGGER.info("Product created: " + entity.getId());

        return mapper.mapProductEntityToProduct(entity);
    }

    /**
     * Reserves stock for specific products.
     *
     * @param reservation              reservation request payload
     * @param authorizationHeaderValue authorization header of the caller
     * @return the reservation details
     */
    @Override
    public Reservation reserveProducts(final Reservation reservation, final String authorizationHeaderValue) {
        LOGGER.info("reserveProducts called");

        validateToken(authorizationHeaderValue);

        if (!verifyThatUserIsInRole(ROLE_CHECKOUT_SERVICE)) {
            throwProblem(Response.Status.FORBIDDEN, "Access Denied",
                    "This endpoint can only be called by the Checkout Service.");
        }

        if (reservation == null || reservation.getItems() == null || reservation.getItems().isEmpty()) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Request", "Reservation items missing");
        }

        ReservationEntity reservationEntity = new ReservationEntity();
        reservationEntity.setId(UUID.randomUUID());
        reservationEntity.setStatus(ReservationEntity.ReservationStatus.PENDING);

        performSafeDatabaseAction(() -> {
            for (ReservationItem reservationItem : reservation.getItems()) {
                processReservationLineItem(reservationItem, reservationEntity);
            }
            dbService.persist(reservationEntity);
            return null;
        }, "Database interruption during reservation");

        return mapper.mapReservationEntityToReservation(reservationEntity);
    }

    /**
     * Confirms a pending reservation.
     *
     * @param reservationId            ID of the reservation to confirm
     * @param reservation              confirmation payload
     * @param authorizationHeaderValue authorization header of the caller
     */
    @Override
    public void confirmReservation(final UUID reservationId, final Reservation reservation, final String authorizationHeaderValue) {
        LOGGER.info("confirmReservation called: " + reservationId);

        validateToken(authorizationHeaderValue);

        if (!verifyThatUserIsInRole(ROLE_ORDER_SERVICE)) {
            throwProblem(Response.Status.FORBIDDEN, "Access Denied",
                    "This endpoint can only be called by the Order Service.");
        }

        ReservationEntity entity = performSafeDatabaseAction(() -> dbService.findReservation(reservationId), "DB unavailable during lookup");

        if (entity == null) {
            throwProblem(Response.Status.NOT_FOUND, "Not Found", "Reservation ID unknown");
        }

        if (reservation == null || reservation.getStatus() != Reservation.StatusEnum.CONFIRMED) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Status", "Only CONFIRMED is allowed via PATCH");
        }

        performSafeDatabaseAction(() -> {
            entity.setStatus(ReservationEntity.ReservationStatus.CONFIRMED);
            return null;
        }, "Failed to update reservation status");
    }

    /**
     * Cancels a reservation and restores stock.
     *
     * @param reservationId            ID of the reservation to delete
     * @param authorizationHeaderValue authorization header of the caller
     */
    @Override
    public void deleteReservation(final UUID reservationId, final String authorizationHeaderValue) {
        LOGGER.info("deleteReservation called: " + reservationId);

        validateToken(authorizationHeaderValue);

        if (!verifyThatUserIsInRole(ROLE_ORDER_SERVICE)) {
            throwProblem(Response.Status.FORBIDDEN, "Access Denied",
                    "This endpoint can only be called by the Order Service.");
        }

        ReservationEntity entity = performSafeDatabaseAction(() -> dbService.findReservation(reservationId), "DB unavailable");

        if (entity == null) {
            throwProblem(Response.Status.NOT_FOUND, "Not Found", "Reservation ID unknown");
        }

        performSafeDatabaseAction(() -> {
            restoreInventory(entity);
            dbService.remove(entity);
            return null;
        }, "Failed to delete reservation");
    }

    // --- SCHEDULER LOGIC ---

    /**
     * Background job: Checks for PENDING reservations older than 15 minutes,
     * restores their inventory, and deletes them.
     */
    @Scheduled(every = "60s")
    public void pruneExpiredReservations() {
        try {
            LocalDateTime expirationLimit = LocalDateTime.now().minusMinutes(15);
            List<ReservationEntity> pendingReservations = dbService.getPendingReservations();

            List<ReservationEntity> expiredList = pendingReservations.stream()
                    .filter(r -> r.getStatus() == ReservationEntity.ReservationStatus.PENDING)
                    .filter(r -> r.getCreationTimestamp().isBefore(expirationLimit))
                    .toList();

            if (!expiredList.isEmpty()) {
                LOGGER.info("Scheduler: Found " + expiredList.size() + " expired reservations. Cleaning up...");

                for (ReservationEntity expired : expiredList) {
                    restoreInventory(expired);
                    dbService.remove(expired);
                    LOGGER.info("Scheduler: Auto-cancelled reservation " + expired.getId());
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Scheduler: Error during reservation cleanup", e);
        }
    }

    // --- HELPER METHODS ---

    /**
     * Validates the Authorization header and ensures that an authenticated identity is present.
     * Matches the implementation style of CheckoutService.
     *
     * @param authorizationHeaderValue header of the incoming request
     */
    private void validateToken(final String authorizationHeaderValue) {

        if (authorizationHeaderValue == null || authorizationHeaderValue.isBlank()) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Missing Authorization header");
            return;
        }

        if (!authorizationHeaderValue.startsWith(BEARER_PREFIX)) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized",
                    "Authorization header must start with 'Bearer '");
            return;
        }

        String token = authorizationHeaderValue.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Bearer token is empty");
            return;
        }

        if (!verifyThatUserIsLoggedIn()) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Invalid or expired token");
        }
    }

    private boolean verifyThatUserIsLoggedIn() {
        return securityIdentity != null && !securityIdentity.isAnonymous() && securityIdentity.getPrincipal() != null && securityIdentity.getPrincipal().getName() != null;
    }

    private boolean verifyThatUserIsInRole(final String roleName) {
        return securityIdentity != null && !securityIdentity.isAnonymous() && securityIdentity.hasRole(roleName);
    }

    private void validateProductPayload(final Product product) {
        if (product == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Body", "Product body is missing");
        }
        if (product.getPrice() == null || product.getPrice() < 0) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Price", "Price cannot be negative");
        }
        if (product.getStock() == null || product.getStock() < 0) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Stock", "Stock cannot be negative");
        }
    }

    private ProductEntity createProductEntity(final Product product) {
        ProductEntity entity = new ProductEntity();
        entity.setId(UUID.randomUUID());
        entity.setName(product.getName());
        entity.setPrice(product.getPrice());
        entity.setStock(product.getStock());
        entity.setShortDescription(product.getShortDescription());
        entity.setDescription(product.getDescription());

        if (product.getProductType() != null) {
            entity.setProductType(product.getProductType().name());
        }
        return entity;
    }

    private void processReservationLineItem(final ReservationItem reservationItem, final ReservationEntity reservationEntity) {
        UUID productId = parseProductId(reservationItem.getProductId());

        int quantity = reservationItem.getQuantity();
        if (quantity <= 0) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Quantity", "Quantity must be > 0");
        }

        ProductEntity product = dbService.getProductEntityWithLockAndTimeout(productId);

        if (product == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Product Not Found", "ID: " + productId);
        }
        if (product.getStock() < quantity) {
            throwProblem(Response.Status.BAD_REQUEST, "Out of Stock",
                    "Product '" + product.getName() + "' has only " + product.getStock() + " left.");
        }

        product.setStock(product.getStock() - quantity);
        reservationEntity.addItem(new ReservationItemEntity(product.getId(), quantity));
    }

    private UUID parseProductId(final Object rawId) {
        if (rawId == null) {
            throw new IllegalArgumentException("Product ID is null");
        }
        try {
            return UUID.fromString(rawId.toString());
        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.FINE, "Invalid UUID format provided", e);
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Format", "Product ID is not a valid UUID");
            return null;
        }
    }

    private void restoreInventory(final ReservationEntity entity) {
        for (ReservationItemEntity item : entity.getItems()) {
            ProductEntity product = dbService.getProductEntityWithLockAndTimeout(item.getProductId());
            if (product != null) {
                product.setStock(product.getStock() + item.getQuantity());
                LOGGER.info("Restocked product " + product.getId() + " by " + item.getQuantity());
            }
        }
    }

    /**
     * Wraps a risky database action in a safety net.
     * If the database fails, this method catches the crash and translates it into a clean HTTP 503 error.
     *
     * @param databaseAction        The specific logic to execute (e.g., finding or persisting data).
     * @param failureContextMessage A descriptive error message to log if the database is unreachable.
     * @param <R>              The type of data this action is expected to return (e.g., Product or List).
     * @return The result of the database action if successful.
     */
    private <R> R performSafeDatabaseAction(final Supplier<R> databaseAction, final String failureContextMessage) {
        try {
            return databaseAction.get();
        } catch (PersistenceException e) {
            LOGGER.log(Level.SEVERE, failureContextMessage, e);
            throwProblem(Response.Status.SERVICE_UNAVAILABLE, "Service Unavailable", failureContextMessage);
            return null;
        } catch (WebApplicationException e) {
            throw e;
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Unexpected Error", e);
            throwProblem(Response.Status.INTERNAL_SERVER_ERROR, "Internal Error", "An unexpected error occurred");
            return null;
        }
    }

    /**
     * Centralized exception generation, matching CheckoutService style.
     *
     * @param status the HTTP status code
     * @param title  short error summary
     * @param detail detailed error message
     */
    private void throwProblem(final Response.Status status, final String title, final String detail) {
        Problem problem = new Problem();
        problem.setStatus(status.getStatusCode());
        problem.setTitle(title);
        problem.setDetail(detail);
        problem.setInstance("http://localhost:8082/");
        throw new WebApplicationException(detail, Response.status(status).entity(problem).build());
    }
}