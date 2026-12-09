package com.abug.inventory.infrastructure.messaging;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:checkout-kafka-config;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "app.checkout.enabled=true", "spring.kafka.listener.auto-startup=false"})
class InventoryCheckoutKafkaConfigTest {
    @Autowired ApplicationContext context;
    @Autowired KafkaListenerEndpointRegistry registry;
    @Test void enabledParticipantRegistersIndependentStringListenerWithoutConnectingDuringTest() {
        assertThat(context.getBeansOfType(InventoryCheckoutConsumer.class)).hasSize(1);
        assertThat(context.getBeansOfType(InventoryCheckoutOutboxPublisher.class)).hasSize(1);
        assertThat(registry.getListenerContainers()).hasSize(1).allSatisfy(container -> {
            assertThat(container.isRunning()).isFalse();
            assertThat(container.getContainerProperties().getTopics()).containsExactly("checkout.inventory.commands.v1");
            assertThat(container.getContainerProperties().getGroupId()).isEqualTo("inventory-checkout-v1");
        });
    }
}
