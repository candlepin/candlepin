package org.candlepin.spec;

import org.candlepin.dto.api.client.v1.ConsumerDTO;
import org.candlepin.dto.api.client.v1.OwnerDTO;
import org.candlepin.spec.bootstrap.client.ApiClient;
import org.candlepin.spec.bootstrap.client.ApiClients;
import org.candlepin.spec.bootstrap.client.SpecTest;
import org.candlepin.spec.bootstrap.data.builder.Consumers;
import org.candlepin.spec.bootstrap.data.builder.Owners;
import org.junit.jupiter.api.Test;

@SpecTest
public class BrokerSpecTest {

    @Test
    public void test() throws Exception {
        ApiClient adminClient = ApiClients.admin();
        OwnerDTO owner = adminClient.owners().createOwner(Owners.random().autobindDisabled(true));

        int numberOfConsumers = 500;
        for (int i = 0; i < numberOfConsumers; i++) {
            ConsumerDTO consumer = adminClient.consumers().createConsumer(Consumers.random(owner));
            System.out.println("Consumer created - " + consumer.getUuid());

            Thread.sleep(100);
        }
    }

}