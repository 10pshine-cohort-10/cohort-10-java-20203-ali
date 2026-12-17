package com.alishan.contactmanager.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.alishan.contactmanager.entity.Contact;

import jakarta.persistence.LockModeType;

public interface ContactRepository extends JpaRepository<Contact, Long> {

    List<Contact> findAllByUser_Id(Long userId);

    Optional<Contact> findByIdAndUser_Id(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Contact> findForUpdateByIdAndUser_Id(Long id, Long userId);
}