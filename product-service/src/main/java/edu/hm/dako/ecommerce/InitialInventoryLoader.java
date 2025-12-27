package edu.hm.dako.ecommerce;

import io.quarkus.runtime.Startup;
import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.transaction.Transactional;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * Initializes the database with test products when the application starts.
 */
@Singleton
@Startup
public class InitialInventoryLoader {

    private static final Logger LOGGER = Logger.getLogger(InitialInventoryLoader.class.getName());

    @Inject
    private DBService dbService;

    /**
     * Checks if the inventory is empty and creates default products.
     * Runs automatically at startup.
     */
    @Transactional
    @PostConstruct
    public void fillInventory() {
        if (dbService.getAllProducts().isEmpty()) {
            LOGGER.info("Database is empty. Creating test products...");
            createProduct("Organic Dry Dog Kibble", 50, 19.99, "DOG_FOOD", "Grain-free dry food for dogs", "Crunchy bites rich in protein and fiber. It is prepared with free-range chicken and wholesome vegetables for active dogs.");
            createProduct("Savory Salmon Cat Bites", 50, 6.49, "CAT_FOOD", "Soft treats for cats", "Tender bite-sized pieces made from wild-caught salmon. They are enriched with Omega-3 fatty acids to promote a shiny coat.");
            createProduct("Exotic Bird Nut Blend", 180, 7.49, "BIRD_FOOD", "Nutrient-rich mix for birds", "A diverse selection of sunflower seeds, peanuts, and dried papaya. It provides high energy and stimulation for large birds.");
            createProduct("Wet Dog Food Mix", 40, 25.99, "DOG_FOOD", "Wet food for dogs", "Moisture-rich food with soft texture. It is made by combining cooked meat, vegetables, and grains.");
            createProduct("Spirulina Fish Wafers", 130, 6.99, "FISH_FOOD", "Sinking wafers for bottom feeders", "Nutrient-dense wafers made from pure spirulina algae. They support the immune system and digestion of catfish and loaches.");
            LOGGER.info("Test products created.");
        }
    }

    private void createProduct(final String name, final int stock, final double price, final String type, final String shortDesc, final String desc) {
        ProductEntity productEntity = new ProductEntity();
        productEntity.setId(UUID.randomUUID());
        productEntity.setName(name);
        productEntity.setPrice(price);
        productEntity.setStock(stock);
        productEntity.setProductType(type);
        productEntity.setShortDescription(shortDesc);
        productEntity.setDescription(desc);
        dbService.persist(productEntity);
    }
}