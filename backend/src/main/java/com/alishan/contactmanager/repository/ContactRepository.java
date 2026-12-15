package com.alishan.contactmanager.repository;

import com.alishan.contactmanager.entity.Contact;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ContactRepository extends JpaRepository<Contact, Long> {

    List<Contact> findAllByUser_Id(Long userId);

    Optional<Contact> findByIdAndUser_Id(Long id, Long userId);
}