package edu.hm.dako.ecommerce;

import edu.hm.dako.model.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Acts as the translation layer between the persistence model (Entities) and the external API representation (DTOs).
 * This mapper ensures that internal database structures are correctly converted into client-consumable formats.
 */
@ApplicationScoped
public class ProductMapper {

    private static final Logger LOGGER = Logger.getLogger(ProductMapper.class.getName());

    @Inject
    private DBService dbService;

    /**
     * Transforms a raw database product entry into a client-consumable API object.
     * Safely handles type conversions for product categories.
     *
     * @param productEntity The internal database record of the product.
     * @return The data transfer object ready for API response.
     */
    public Product mapProductEntityToProduct(final ProductEntity productEntity) {
        Product product = new Product();
        product.setId(productEntity.getId());
        product.setName(productEntity.getName());
        product.setPrice(productEntity.getPrice());
        product.setStock(productEntity.getStock());
        product.setShortDescription(productEntity.getShortDescription());
        product.setDescription(productEntity.getDescription());

        if (productEntity.getProductType() != null) {
            try {
                product.setProductType(Product.ProductTypeEnum.valueOf(productEntity.getProductType()));
            } catch (IllegalArgumentException e) {
                LOGGER.warning("Unknown ProductType in DB: " + productEntity.getProductType());
            }
        }
        return product;
    }

    /**
     * Reconstructs a full reservation object for the API, including its current lifecycle status and associated line items.
     *
     * @param reservationEntity The persistent reservation record to be mapped.
     * @return A complete reservation DTO containing all item details.
     */
    public Reservation mapReservationEntityToReservation(final ReservationEntity reservationEntity) {
        Reservation reservation = new Reservation();
        reservation.setReservationId(reservationEntity.getId());

        if (reservationEntity.getStatus() != null) {
            try {
                reservation.setStatus(Reservation.StatusEnum.valueOf(reservationEntity.getStatus().name()));
            } catch (IllegalArgumentException e) {
                LOGGER.warning("Status mapping mismatch for reservation " + reservationEntity.getId());
            }
        }

        List<ReservationItem> reservationItems = reservationEntity.getItems().stream()
                .map(this::mapToReservationItem)
                .collect(Collectors.toList());

        reservation.setItems(reservationItems);
        return reservation;
    }

    private ReservationItem mapToReservationItem(final ReservationItemEntity itemEntity) {
        ReservationItem reservationItem = new ReservationItem();

        reservationItem.setProductId(itemEntity.getProductId());
        reservationItem.setQuantity(itemEntity.getQuantity());

        ProductEntity product = dbService.findProduct(itemEntity.getProductId());

        if (product != null) {
            reservationItem.setName(product.getName());
            reservationItem.setPrice(product.getPrice());
            reservationItem.setShortDescription(product.getShortDescription());
            reservationItem.setDescription(product.getDescription());

            if (product.getProductType() != null) {
                try {
                    reservationItem.setProductType(product.getProductType());
                } catch (IllegalArgumentException e) {
                    LOGGER.warning("Ignored invalid product type for product " + product.getId());
                }
            }
        } else {
            reservationItem.setName("Deleted Product");
        }

        return reservationItem;
    }
}
