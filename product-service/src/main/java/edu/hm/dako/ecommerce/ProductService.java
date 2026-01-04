package edu.hm.dako.ecommerce;

import edu.hm.dako.ProductServiceApi;
import edu.hm.dako.model.*;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Implements the REST endpoints for product management.
 * Orchestrates interactions between the database, security validation, and inventory logic.
 */
@ApplicationScoped
@Transactional
public class ProductService implements ProductServiceApi {

    private static final Logger LOGGER = Logger.getLogger(ProductService.class.getName());

    private static final String ROLE_ADMIN = "webshopadmin";
    private static final String ROLE_CHECKOUT_SERVICE = "checkout-service";
    private static final String ROLE_ORDER_SERVICE = "order-service";

    private static final int MAX_PRICE_DECIMALS = 2;

    @Inject
    private DBService dbService;

    @Inject
    private ProductMapper mapper;

    @Inject
    private SecurityValidator securityValidator;
    @Inject
    private InventoryManager inventoryManager;
    @Inject
    private ProductServiceUtils utils;

    @Override
    public ProductList getProducts(final String authorizationHeaderValue) {
        LOGGER.info("getProducts called");

        List<ProductEntity> entities = dbService.getAllProducts();

        ProductList list = new ProductList();
        list.setItems(entities.stream().map(mapper::mapProductEntityToProduct).collect(Collectors.toList()));
        return list;
    }

    @Override
    public Product addProduct(final Product product, final String authorizationHeaderValue) {
        LOGGER.info("addProduct called");

        securityValidator.validateToken(authorizationHeaderValue);
        securityValidator.ensureUserHasRole(ROLE_ADMIN);

        validateProductPayload(product);

        ProductEntity entity = createProductEntity(product);

        dbService.persist(entity);

        LOGGER.info("Product created: " + entity.getId());
        return mapper.mapProductEntityToProduct(entity);
    }

    @Override
    public Reservation reserveProducts(final Reservation reservation, final String authorizationHeaderValue) {
        LOGGER.info("reserveProducts called");

        securityValidator.validateToken(authorizationHeaderValue);
        securityValidator.ensureUserHasRole(ROLE_CHECKOUT_SERVICE);

        if (reservation == null || reservation.getItems() == null || reservation.getItems().isEmpty()) {
            utils.throwProblem(Response.Status.BAD_REQUEST, "Invalid Request", "Reservation items missing");
        }

        ReservationEntity reservationEntity = new ReservationEntity();
        reservationEntity.setId(UUID.randomUUID());
        reservationEntity.setStatus(ReservationEntity.ReservationStatus.PENDING);

        for (ReservationItem reservationItem : reservation.getItems()) {
            inventoryManager.processReservationLineItem(reservationItem, reservationEntity);
        }
        dbService.persist(reservationEntity);

        return mapper.mapReservationEntityToReservation(reservationEntity);
    }

    @Override
    public void confirmReservation(final UUID reservationId, final Reservation reservation, final String authorizationHeaderValue) {
        LOGGER.info("confirmReservation called: " + reservationId);

        securityValidator.validateToken(authorizationHeaderValue);
        securityValidator.ensureUserHasRole(ROLE_ORDER_SERVICE);

        ReservationEntity entity = dbService.findReservation(reservationId);

        if (entity == null) {
            utils.throwProblem(Response.Status.NOT_FOUND, "Not Found", "Reservation ID unknown");
        }

        if (reservation == null || !ReservationEntity.ReservationStatus.CONFIRMED.name().equals(reservation.getStatus())) {
            utils.throwProblem(Response.Status.BAD_REQUEST, "Invalid Status", "Only CONFIRMED is allowed via PATCH");
        }

        entity.setStatus(ReservationEntity.ReservationStatus.CONFIRMED);
    }

    @Override
    public void deleteReservation(final UUID reservationId, final String authorizationHeaderValue) {
        LOGGER.info("deleteReservation called: " + reservationId);

        securityValidator.validateToken(authorizationHeaderValue);
        boolean isOrderService = securityValidator.userHasRole(ROLE_ORDER_SERVICE);
        boolean isCheckoutService = securityValidator.userHasRole(ROLE_CHECKOUT_SERVICE);

        if (!isOrderService && !isCheckoutService) {
            LOGGER.warning("Access denied. User needs " + ROLE_ORDER_SERVICE + " or " + ROLE_CHECKOUT_SERVICE);
            utils.throwProblem(Response.Status.FORBIDDEN, "Forbidden", "Access Denied");
        }

        ReservationEntity entity = dbService.findReservation(reservationId);

        if (entity == null) {
            utils.throwProblem(Response.Status.NOT_FOUND, "Not Found", "Reservation ID unknown");
        }

        if (entity.getStatus() == ReservationEntity.ReservationStatus.CANCELLED) {
            LOGGER.info("Reservation " + reservationId + " is already cancelled. Ignoring request.");
            return;
        }

        inventoryManager.restoreInventory(entity);

        entity.setStatus(ReservationEntity.ReservationStatus.CANCELLED);
    }

    /**
     * Background job that cleans up expired reservations.
     * Runs every 60 seconds and removes PENDING reservations older than 15 minutes.
     * Exceptions are not caught here but handled by the Quarkus Scheduler framework.
     */
    @Scheduled(every = "10s")
    public void pruneExpiredReservations() {
        LOGGER.info("Scheduler: Checking for expired reservations...");
        LocalDateTime expirationLimit = LocalDateTime.now().minusSeconds(30);

        List<ReservationEntity> pendingReservations = dbService.getPendingReservations();

        for (ReservationEntity reservation : pendingReservations) {
            LOGGER.info("Checking ID: " + reservation.getId() + " | Created: " + reservation.getCreationTimestamp());
            if (reservation.getCreationTimestamp().isBefore(expirationLimit)) {

                LOGGER.info("Scheduler: Found expired reservation " + reservation.getId());

                inventoryManager.restoreInventory(reservation);
                reservation.setStatus(ReservationEntity.ReservationStatus.CANCELLED);

                LOGGER.info("Scheduler: Auto-cancelled reservation " + reservation.getId());
            }
        }
    }

    private void validateProductPayload(final Product product) {
        if (product == null) {
            utils.throwProblem(Response.Status.BAD_REQUEST, "Invalid Body", "Product body is missing");
        }

        if (product.getPrice() == null || product.getPrice() < 0) {
            utils.throwProblem(Response.Status.BAD_REQUEST, "Invalid Price", "Price cannot be negative");
        }

        String priceText = String.valueOf(product.getPrice());
        int dotIndex = priceText.indexOf('.');

        if (dotIndex != -1) {
            int decimals = priceText.length() - dotIndex - 1;
            if (decimals > MAX_PRICE_DECIMALS) {
                utils.throwProblem(Response.Status.BAD_REQUEST, "Invalid Price", "Price must not have more than 2 decimal places");
            }
        }

        if (product.getStock() == null || product.getStock() < 0) {
            utils.throwProblem(Response.Status.BAD_REQUEST, "Invalid Stock", "Stock cannot be negative");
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
            entity.setProductType(product.getProductType());
        }
        return entity;
    }
}