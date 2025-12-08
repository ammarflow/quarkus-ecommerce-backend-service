package edu.hm.dako.ecommerce;

import edu.hm.dako.ProductServiceApi;
import edu.hm.dako.model.*;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.UUID;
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
    private static final String ROLE_ADMIN = "webshopadmin";

    @Inject
    private DBService dbService;

    @Inject
    private SecurityIdentity securityIdentity;

    @Override
    public ProductList getProducts(final String authorizationHeaderValue) {
        LOGGER.info("getProducts called");
        List<ProductEntity> entities = dbService.getAllProducts();

        ProductList list = new ProductList();
        // Umwandlung von Entity -> DTO mittels Hilfsmethode unten
        list.setItems(entities.stream().map(this::mapEntityToDto).collect(Collectors.toList()));

        return list;
    }

    @Override
    public Product addProduct(final Product productDto, final String authorizationHeaderValue) {
        LOGGER.info("addProduct called");
        verifyUserIsAdmin();

        if (productDto == null) {
            throw createException(Response.Status.BAD_REQUEST, "Invalid Body", "Product body is missing");
        }
        if (productDto.getPrice() == null || productDto.getPrice() < 0) {
            throw createException(Response.Status.BAD_REQUEST, "Invalid Price", "Price cannot be negative");
        }
        if (productDto.getStock() == null || productDto.getStock() < 0) {
            throw createException(Response.Status.BAD_REQUEST, "Invalid Stock", "Stock cannot be negative");
        }

        ProductEntity entity = new ProductEntity();
        entity.setId(UUID.randomUUID());
        entity.setName(productDto.getName());
        entity.setPrice(productDto.getPrice());
        entity.setStock(productDto.getStock());
        entity.setShortDescription(productDto.getShortDescription());
        entity.setDescription(productDto.getDescription());

        if (productDto.getProductType() != null) {
            entity.setProductType(productDto.getProductType().name());
        }

        dbService.persist(entity);
        LOGGER.info("Product created: " + entity.getId());

        return mapEntityToDto(entity);
    }

    @Override
    public Reservation reserveProducts(final Reservation reservationRequest, final String authorization) {
        LOGGER.info("reserveProducts called");

        if (reservationRequest == null || reservationRequest.getItems() == null || reservationRequest.getItems().isEmpty()) {
            throw createException(Response.Status.BAD_REQUEST, "Invalid Request", "Reservation items missing");
        }

        ReservationEntity reservationEntity = new ReservationEntity();
        reservationEntity.setId(UUID.randomUUID());
        reservationEntity.setStatus(ReservationEntity.ReservationStatus.PENDING);

        for (ReservationItem itemDto : reservationRequest.getItems()) {
            UUID productId;
            try {
                Object rawId = itemDto.getProductId();

                if (rawId == null) {
                    throw new IllegalArgumentException("Product ID is null");
                }

                productId = UUID.fromString(rawId.toString());

            } catch (IllegalArgumentException e) {
                throw createException(Response.Status.BAD_REQUEST, "Invalid Format", "Product ID is not a valid UUID");
            }

            int quantity = itemDto.getQuantity();
            if (quantity <= 0) {
                throw createException(Response.Status.BAD_REQUEST, "Invalid Quantity", "Quantity must be > 0");
            }

            ProductEntity product = dbService.getProductEntityWithLockAndTimeout(productId);

            if (product == null) {
                throw createException(Response.Status.BAD_REQUEST, "Product Not Found", "ID: " + productId);
            }
            if (product.getStock() < quantity) {
                throw createException(Response.Status.BAD_REQUEST, "Out of Stock",
                        "Product '" + product.getName() + "' has only " + product.getStock() + " left.");
            }

            product.setStock(product.getStock() - quantity);

            reservationEntity.addItem(new ReservationItemEntity(product.getId(), quantity));
        }

        dbService.persist(reservationEntity);

        return mapReservationEntityToDto(reservationEntity);
    }

    @Override
    public void confirmReservation(final UUID reservationId, final Reservation reservation, final String auth) {
        LOGGER.info("confirmReservation called: " + reservationId);

        ReservationEntity entity = dbService.findReservation(reservationId);
        if (entity == null) {
            throw createException(Response.Status.NOT_FOUND, "Not Found", "Reservation ID unknown");
        }

        if (reservation == null || reservation.getStatus() != Reservation.StatusEnum.CONFIRMED) {
            throw createException(Response.Status.BAD_REQUEST, "Invalid Status", "Only CONFIRMED is allowed via PATCH");
        }

        entity.setStatus(ReservationEntity.ReservationStatus.CONFIRMED);

    }

    @Override
    public void deleteReservation(final UUID reservationId, final String auth) {
        LOGGER.info("deleteReservation called: " + reservationId);

        ReservationEntity entity = dbService.findReservation(reservationId);
        if (entity == null) {
            throw createException(Response.Status.NOT_FOUND, "Not Found", "Reservation ID unknown");
        }

        for (ReservationItemEntity item : entity.getItems()) {
            ProductEntity product = dbService.getProductEntityWithLockAndTimeout(item.getProductId());
            if (product != null) {
                product.setStock(product.getStock() + item.getQuantity());
                LOGGER.info("Restocked product " + product.getId() + " by " + item.getQuantity());
            }
        }

        dbService.remove(entity);
    }

    private Product mapEntityToDto(ProductEntity entity) {
        Product dto = new Product();
        dto.setId(entity.getId());
        dto.setName(entity.getName());
        dto.setPrice(entity.getPrice());
        dto.setStock(entity.getStock());
        dto.setShortDescription(entity.getShortDescription());
        dto.setDescription(entity.getDescription());

        if (entity.getProductType() != null) {
            try {
                dto.setProductType(Product.ProductTypeEnum.valueOf(entity.getProductType()));
            } catch (IllegalArgumentException e) {
                LOGGER.warning("Unknown ProductType in DB: " + entity.getProductType());
            }
        }
        return dto;
    }

    private Reservation mapReservationEntityToDto(ReservationEntity entity) {
        Reservation dto = new Reservation();
        dto.setReservationId(entity.getId());

        if (entity.getStatus() != null) {
            try {
                dto.setStatus(Reservation.StatusEnum.valueOf(entity.getStatus().name()));
            } catch (IllegalArgumentException e) {
                LOGGER.warning("Status mapping mismatch for reservation " + entity.getId());
            }
        }

        List<ReservationItem> itemDtos = entity.getItems().stream()
                .map(this::createItemDtoWithProductDetails)
                .collect(Collectors.toList());

        dto.setItems(itemDtos);
        return dto;
    }

    private ReservationItem createItemDtoWithProductDetails(ReservationItemEntity itemEntity) {
        ReservationItem itemDto = new ReservationItem();

        itemDto.setProductId(itemEntity.getProductId());
        itemDto.setQuantity(itemEntity.getQuantity());

        ProductEntity product = dbService.findProduct(itemEntity.getProductId());

        if (product != null) {
            itemDto.setName(product.getName());
            itemDto.setPrice(product.getPrice());
            itemDto.setShortDescription(product.getShortDescription());
            itemDto.setDescription(product.getDescription());

            if (product.getProductType() != null) {
                try {
                    itemDto.setProductType(product.getProductType());
                } catch (IllegalArgumentException e) {
                    LOGGER.warning("Ignored invalid product type for product " + product.getId());
                }
            }
        } else {
            itemDto.setName("Deleted Product");
        }

        return itemDto;
    }

    private void verifyUserIsAdmin() {
        if (!verifyThatUserIsLoggedIn()) {
            throw createException(Response.Status.UNAUTHORIZED, "Unauthorized", "User is not logged in");
        }
        if (!securityIdentity.hasRole(ROLE_ADMIN)) {
            throw createException(Response.Status.FORBIDDEN, "Forbidden", "User requires admin permissions");
        }
    }

    private boolean verifyThatUserIsLoggedIn() {
        return securityIdentity != null && !securityIdentity.isAnonymous() && securityIdentity.getPrincipal() != null && securityIdentity.getPrincipal().getName() != null;
    }

    private WebApplicationException createException(Response.Status status, String title, String detail) {
        Problem problem = new Problem();
        problem.setTitle(title);
        problem.setDetail(detail);
        problem.setStatus(status.getStatusCode());
        problem.setInstance("/product-service");

        return new WebApplicationException(Response.status(status).type("application/problem+json").entity(problem).build());
    }
}