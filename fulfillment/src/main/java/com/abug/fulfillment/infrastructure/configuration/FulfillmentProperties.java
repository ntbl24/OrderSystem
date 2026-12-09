package com.abug.fulfillment.infrastructure.configuration;

import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "fulfillment")
public class FulfillmentProperties {

    private UUID defaultLocationId;
    private String defaultLocationCode = "DEFAULT";
    private String defaultLocationName = "Default Warehouse";

    private Scheduling scheduling = new Scheduling();
    private Kafka kafka = new Kafka();
    private Services services = new Services();

    @Getter
    @Setter
    public static class Scheduling {
        private boolean enabled = true;
        private long outboxPollMs = 1000L;
        private long reconciliationPollMs = 30000L;
        private long creatingStuckSeconds = 300L;
        private long openSlaHours = 24L;
    }

    @Getter
    @Setter
    public static class Kafka {
        private boolean enabled = true;
        private Topics topics = new Topics();

        @Getter
        @Setter
        public static class Topics {
            private String orderEvents = "order.fulfillment.events.v1";
            private String fulfillmentEvents = "fulfillment.events.v1";
        }
    }

    @Getter
    @Setter
    public static class Services {
        private ServiceEndpoint inventory = new ServiceEndpoint("http://localhost:8091/inventory", "", false);
        private ServiceEndpoint order = new ServiceEndpoint("http://localhost:8083/order", "", false);

        @Getter
        @Setter
        public static class ServiceEndpoint {
            private String url;
            private String serviceToken;
            private boolean validateLocationOnStartup;

            public ServiceEndpoint() {
            }

            public ServiceEndpoint(String url, String serviceToken, boolean validateLocationOnStartup) {
                this.url = url;
                this.serviceToken = serviceToken;
                this.validateLocationOnStartup = validateLocationOnStartup;
            }
        }
    }
}

