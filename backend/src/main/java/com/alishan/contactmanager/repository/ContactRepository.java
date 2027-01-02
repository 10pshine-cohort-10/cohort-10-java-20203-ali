package com.alishan.contactmanager.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.alishan.contactmanager.entity.Contact;

import jakarta.persistence.LockModeType;

public interface ContactRepository extends JpaRepository<Contact, Long> {

    Page<Contact> findAllByUser_Id(
            Long userId, Pageable pageable);

    long countByUser_Id(Long userId);

    Optional<Contact> findByIdAndUser_Id(
            Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Contact> findForUpdateByIdAndUser_Id(
            Long id, Long userId);

    @Query("""
            SELECT c FROM Contact c
            WHERE c.user.id = :userId
            AND (
                LOWER(c.firstName) LIKE :pattern ESCAPE '!'
                OR LOWER(c.lastName) LIKE :pattern ESCAPE '!'
                OR LOWER(CONCAT(CONCAT(c.firstName, ' '), c.lastName))
                    LIKE :pattern ESCAPE '!'
                OR EXISTS (
                    SELECT e.id FROM ContactEmail e
                    WHERE e.contact = c
                    AND LOWER(e.email) LIKE :pattern ESCAPE '!'
                )
                OR EXISTS (
                    SELECT p.id FROM ContactPhone p
                    WHERE p.contact = c
                    AND p.phoneNumber LIKE :pattern ESCAPE '!'
                )
            )
            """)
    Page<Contact> searchContacts(
            @Param("userId") Long userId,
            @Param("pattern") String pattern,
            Pageable pageable);
}