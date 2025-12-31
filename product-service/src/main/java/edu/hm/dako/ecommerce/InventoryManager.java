package edu.hm.dako.ecommerce;

import edu.hm.dako.model.ReservationItem;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * Manages core inventory logic including stock checking, locking, and updating.
 * Handles the business logic for reserving and restocking products.
 */
@ApplicationScoped
public class InventoryManager {

    private static final Logger LOGGER = Logger.getLogger(InventoryManager.class.getName());

    @Inject
    private DBService dbService;

    @Inject
    private ProductServiceUtils utils;

    /**
     * Processes a single line item for a reservation.
     * Locks the product, checks for sufficient stock, deducts the quantity, and adds the item to the reservation.
     *
     * @param reservationItem   The item DTO containing product ID and quantity.
     * @param reservationEntity The parent reservation entity to attach the item to.
     */
    public void processReservationLineItem(final ReservationItem reservationItem, final ReservationEntity reservationEntity) {
        UUID productId = utils.parseProductId(reservationItem.getProductId());
        int quantity = reservationItem.getQuantity();

        if (quantity <= 0) {
            utils.throwProblem(Response.Status.BAD_REQUEST, "Invalid Quantity", "Quantity must be > 0");
        }

        ProductEntity product = dbService.getProductEntityWithLockAndTimeout(productId);

        if (product == null) {
            utils.throwProblem(Response.Status.BAD_REQUEST, "Product Not Found", "ID: " + productId);
        }
        if (product.getStock() < quantity) {
            utils.throwProblem(Response.Status.BAD_REQUEST, "Out of Stock",
                    "Product '" + product.getName() + "' has only " + product.getStock() + " left.");
        }

        product.setStock(product.getStock() - quantity);
        reservationEntity.addItem(new ReservationItemEntity(product.getId(), quantity));

        LOGGER.info("Stock reserved/reduced for Product " + productId
                + ". Amount: " + quantity
                + ". New Stock: " + product.getStock());
    }

    /**
     * Restores the inventory for a cancelled or expired reservation.
     * Locks each product to safely increase the stock level back to its previous state.
     *
     * @param entity The reservation entity containing the items to restore.
     */
    public void restoreInventory(final ReservationEntity entity) {
        if (entity.getStatus() == ReservationEntity.ReservationStatus.CANCELLED) {
            LOGGER.warning("Attempted to restore inventory for already CANCELLED reservation...");
            return;
        }
        for (ReservationItemEntity item : entity.getItems()) {
            ProductEntity product = dbService.getProductEntityWithLockAndTimeout(item.getProductId());
            if (product != null) {
                product.setStock(product.getStock() + item.getQuantity());
                LOGGER.info("Restocked product " + product.getId()
                        + " by " + item.getQuantity()
                        + ". New Stock: " + product.getStock());
            }
        }
    }
}