package com.treasury.billing.service;

import com.treasury.billing.domain.Customer;
import com.treasury.billing.error.BadRequestException;
import com.treasury.billing.error.NotFoundException;
import com.treasury.billing.repository.CustomerRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customers;

    public CustomerService(CustomerRepository customers) {
        this.customers = customers;
    }

    @Transactional
    public CustomerDetails create(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new BadRequestException("Name is required");
        }
        if (trimmed.length() > 200) {
            throw new BadRequestException("Name must be at most 200 characters");
        }
        Customer saved = customers.save(new Customer(trimmed));
        return new CustomerDetails(saved.getId(), saved.getName());
    }

    @Transactional(readOnly = true)
    public List<CustomerDetails> list(String name) {
        String query = name == null ? "" : name.trim();
        List<Customer> found = query.isEmpty()
                ? customers.findAllByOrderByNameAscIdAsc()
                : customers.findByNameContainingIgnoreCaseOrderByNameAscIdAsc(query);
        return found.stream()
                .map(customer -> new CustomerDetails(customer.getId(), customer.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerDetails get(Long id) {
        Customer customer = customers.findById(id)
                .orElseThrow(() -> new NotFoundException("Customer " + id + " was not found"));
        return new CustomerDetails(customer.getId(), customer.getName());
    }
}
