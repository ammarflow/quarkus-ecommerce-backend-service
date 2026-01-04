package edu.hm.dako.ecommerce.scheduler;

import edu.hm.dako.ecommerce.messaging.BasketEventPublisher;
import edu.hm.dako.ecommerce.messaging.BasketPublishException;
import edu.hm.dako.ecommerce.persistence.BasketEntity;
import edu.hm.dako.ecommerce.persistence.DBService;
import edu.hm.dako.ecommerce.persistence.PublishState;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Periodically publishes basket events for baskets that are stored in the database but not yet published.
 *
 * <p>
 * This implements a simple retry mechanism: baskets start in {@link PublishState#NEW} and are retried
 * until publishing succeeds ({@link PublishState#PUBLISHED}) or a maximum number of attempts is reached
 * ({@link PublishState#FAILED}).
 * </p>
 */
@ApplicationScoped
public class BasketPublishScheduler {

    private static final Logger LOGGER = Logger.getLogger(BasketPublishScheduler.class.getName());

    private static final int BATCH_SIZE = 25;
    private static final int MAX_ATTEMPTS = 10;
    private static final int MAX_ERROR_LEN = 1000;

    @Inject
    private DBService dbService;

    @Inject
    private BasketEventPublisher basketEventPublisher;

    /**
     * Returns a non-null string for safe log messages.
     *
     * @param message message (maybe null)
     * @return empty string if message is null, otherwise the message
     */
    private static String safeMsg(final String message) {
        return message == null ? "" : message;
    }

    /**
     * Truncates a string to {@link #MAX_ERROR_LEN}.
     *
     * @param s input string (may be null)
     * @return truncated string (or null)
     */
    private static String truncate(final String s) {
        if (s == null) {
            return null;
        }
        if (s.length() <= MAX_ERROR_LEN) {
            return s;
        }
        return s.substring(0, MAX_ERROR_LEN);
    }

    /**
     * Publishes up to {@link #BATCH_SIZE} pending baskets.
     * Uses a new transaction so attempts/errors are persisted even if publishing fails.
     */
    @Scheduled(every = "10s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    @Transactional(Transactional.TxType.REQUIRES_NEW)
    void publishPendingBaskets() {
        final List<BasketEntity> pending =
                dbService.findBasketsByPublishState(PublishState.NEW, BATCH_SIZE);

        if (pending.isEmpty()) {
            return;
        }

        LOGGER.info("Scheduler: found " + pending.size() + " baskets to publish");

        for (BasketEntity b : pending) {
            if (b == null || b.getBasketId() == null) {
                continue;
            }

            try {
                basketEventPublisher.publishBasketEvent(b.getBasketId());

                b.setPublishState(PublishState.PUBLISHED);
                b.setPublishAttempts(0);
                b.setLastPublishError(null);

                LOGGER.info("Scheduler: published basketId=" + b.getBasketId());

            } catch (BasketPublishException e) {
                final int attempts = b.getPublishAttempts() + 1;
                b.setPublishAttempts(attempts);

                final String msg = e.getClass().getSimpleName() + ": " + safeMsg(e.getMessage());
                b.setLastPublishError(truncate(msg));

                LOGGER.log(Level.WARNING,
                        "Scheduler: publish failed basketId=" + b.getBasketId()
                                + " attempts=" + attempts, e);

                if (attempts >= MAX_ATTEMPTS) {
                    b.setPublishState(PublishState.FAILED);
                    LOGGER.warning("Scheduler: basketId=" + b.getBasketId()
                            + " marked as FAILED after " + attempts + " attempts");
                }
            }
        }
    }
}