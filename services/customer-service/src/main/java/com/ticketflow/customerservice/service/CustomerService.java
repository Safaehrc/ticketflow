package com.ticketflow.customerservice.service;

import com.ticketflow.customerservice.dto.CustomerRequest;
import com.ticketflow.customerservice.dto.PageResponse;
import com.ticketflow.customerservice.entities.Customer;
import com.ticketflow.customerservice.exceptions.CustomerNotFoundException;
import com.ticketflow.customerservice.exceptions.DuplicateEmailException;
import com.ticketflow.customerservice.exceptions.InvalidIdentityException;
import com.ticketflow.customerservice.repos.CustomerRepo;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CustomerService {

    private final CustomerRepo repo;

    public CustomerService(CustomerRepo repo) {
        this.repo = repo;
    }

    public Customer create(CustomerRequest request) {
        return create(request, null);
    }

    public Customer create(CustomerRequest request, String keycloakSubject) {
        String email = normalize(request.email());
        if (repo.existsByEmail(email)) {
            throw new DuplicateEmailException(email);
        }
        if (keycloakSubject != null && repo.existsByKeycloakSubject(keycloakSubject)) {
            throw new InvalidIdentityException("A customer profile is already linked to this Keycloak account");
        }
        return repo.save(new Customer(
                request.firstName(), request.lastName(), email, request.phone(), keycloakSubject));
    }

    @Transactional
    public Customer getOrCreateForSubject(
            String subject, String email, String firstName, String lastName) {
        if (subject == null || subject.isBlank()) {
            throw new InvalidIdentityException("The access token has no subject");
        }
        return repo.findByKeycloakSubject(subject).orElseGet(() -> {
            if (email == null || email.isBlank()) {
                throw new InvalidIdentityException("The access token must contain an email claim");
            }
            String normalizedEmail = normalize(email);
            int atIndex = normalizedEmail.indexOf('@');
            if (atIndex <= 0 || atIndex == normalizedEmail.length() - 1) {
                throw new InvalidIdentityException("The access token email claim is invalid");
            }
            if (repo.existsByEmail(normalizedEmail)) {
                throw new InvalidIdentityException(
                        "A customer with this email already exists; an administrator must link the Keycloak account");
            }
            String profileFirstName = firstName == null || firstName.isBlank()
                    ? normalizedEmail.substring(0, atIndex)
                    : firstName.trim();
            return repo.save(new Customer(
                    profileFirstName,
                    lastName == null ? "" : lastName.trim(),
                    normalizedEmail,
                    null,
                    subject));
        });
    }

    @Transactional(readOnly = true)
    public Customer get(Long id) {
        return repo.findById(id).orElseThrow(() -> new CustomerNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public List<Customer> list() {
        return repo.findAll();
    }

    @Transactional(readOnly = true)
    public PageResponse<Customer> search(String query, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        String normalizedQuery = query == null || query.isBlank() ? null : query.trim();
        var result = repo.search(normalizedQuery,
                PageRequest.of(safePage, safeSize));
        return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    public Customer update(Long id, CustomerRequest request) {
        Customer customer = get(id);
        String email = normalize(request.email());
        if (!customer.getEmail().equals(email) && repo.existsByEmail(email)) {
            throw new DuplicateEmailException(email);
        }
        customer.update(request.firstName(), request.lastName(), email, request.phone());
        return customer;
    }

    public void delete(Long id) {
        repo.delete(get(id));
    }

    public Customer updateForSubject(String subject, CustomerRequest request) {
        Customer customer = repo.findByKeycloakSubject(subject)
                .orElseThrow(() -> new CustomerNotFoundException(subject));
        String email = normalize(request.email());
        if (!customer.getEmail().equals(email) && repo.existsByEmail(email)) {
            throw new DuplicateEmailException(email);
        }
        customer.update(request.firstName(), request.lastName(), email, request.phone());
        return customer;
    }

    private String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
