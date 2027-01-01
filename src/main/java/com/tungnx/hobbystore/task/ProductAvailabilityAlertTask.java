package com.tungnx.hobbystore.task;

import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.tungnx.hobbystore.repository.ProductAvailabilityAlertRepository;
import com.tungnx.hobbystore.service.ProductAvailabilityAlertService;

@Component
public class ProductAvailabilityAlertTask {
    private static final Logger log = LoggerFactory.getLogger(ProductAvailabilityAlertTask.class);
    private final ProductAvailabilityAlertRepository alerts;
    private final ProductAvailabilityAlertService service;

    public ProductAvailabilityAlertTask(ProductAvailabilityAlertRepository alerts, ProductAvailabilityAlertService service) {
        this.alerts = alerts;
        this.service = service;
    }

    @Async
    @Scheduled(cron = "${app.product-alert.cron:0 */15 * * * *}")
    public void sendReadyAlerts() {
        LocalDateTime now = LocalDateTime.now();
        for (Long id : alerts.findReadyForDelivery(now, PageRequest.of(0, 25))) {
            try {
                service.deliver(id, now);
            } catch (RuntimeException ex) {
                log.warn("Product availability alert {} could not be processed ({})", id, ex.getClass().getSimpleName());
            }
        }
    }
}
