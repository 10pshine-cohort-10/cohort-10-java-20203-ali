package com.alishan.contactmanager.service;

import com.alishan.contactmanager.dto.ContactRequest;
import com.alishan.contactmanager.dto.ContactEmailRequest;
import com.alishan.contactmanager.dto.ContactPhoneRequest;
import com.alishan.contactmanager.entity.ContactLabel;
import com.alishan.contactmanager.entity.User;
import com.alishan.contactmanager.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class ContactConcurrencyIntegrationTest {

    @Autowired
    private ContactService contactService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void concurrentUpdates_doNotMixContactCollections() throws Exception {

        TransactionTemplate transaction =
                new TransactionTemplate(transactionManager);

        User user = new User();
        user.setEmail(UUID.randomUUID() + "@example.com");
        user.setFirstName("Ali");
        user.setLastName("Arshad");
        user.setPasswordHash("test-hash");

        Long userId = userRepository.saveAndFlush(user).getId();

        Long contactId = contactService.createContact(
                userId,
                new ContactRequest(
                        "Ali", "Arshad", "Developer",
                        List.of(), List.of()
                )
        ).id();

        ContactRequest firstRequest = new ContactRequest(
                "Ali", "Arshad", "Developer",
                List.of(new ContactEmailRequest(
                        "first@example.com", ContactLabel.WORK)),
                List.of(new ContactPhoneRequest(
                        "+923001111111", ContactLabel.PERSONAL))
        );

        ContactRequest secondRequest = new ContactRequest(
                "Ali", "Arshad", "Developer",
                List.of(new ContactEmailRequest(
                        "second@example.com", ContactLabel.WORK)),
                List.of(new ContactPhoneRequest(
                        "+923002222222", ContactLabel.PERSONAL))
        );

        CountDownLatch firstUpdated = new CountDownLatch(1);
        CountDownLatch secondStarted = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);

        var executor = Executors.newFixedThreadPool(2);

        try {
            var first = executor.submit(() ->
                    transaction.executeWithoutResult(status -> {
                        contactService.updateContact(
                                userId, contactId, firstRequest);

                        firstUpdated.countDown();
                        awaitLatch(releaseFirst);
                    })
            );

            assertTrue(firstUpdated.await(10, TimeUnit.SECONDS));

            var second = executor.submit(() -> {
                secondStarted.countDown();

                return contactService.updateContact(
                        userId, contactId, secondRequest);
            });

            assertTrue(secondStarted.await(10, TimeUnit.SECONDS));

            assertThrows(TimeoutException.class,
                    () -> second.get(500, TimeUnit.MILLISECONDS));

            releaseFirst.countDown();

            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);

            var result = contactService.getContactById(
                    userId, contactId);

            assertEquals(1, result.emails().size());
            assertEquals(1, result.phones().size());

            assertEquals("second@example.com",
                    result.emails().get(0).email());

            assertEquals("+923002222222",
                    result.phones().get(0).phoneNumber());

        } finally {
            releaseFirst.countDown();
            executor.shutdownNow();

            if (executor.awaitTermination(15, TimeUnit.SECONDS)) {
                contactService.deleteContact(userId, contactId);
                userRepository.deleteById(userId);
            }
        }
    }

    private void awaitLatch(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Latch timed out");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }
}