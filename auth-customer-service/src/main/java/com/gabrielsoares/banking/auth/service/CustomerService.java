package com.gabrielsoares.banking.auth.service;

import com.gabrielsoares.banking.auth.domain.entity.Customer;
import com.gabrielsoares.banking.auth.dto.CustomerResponse;
import com.gabrielsoares.banking.auth.dto.UpdateCustomerRequest;
import com.gabrielsoares.banking.auth.repository.CustomerRepository;
import com.gabrielsoares.banking.common.exception.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional(readOnly = true)
    public CustomerResponse getById(UUID customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente não encontrado"));
        return CustomerResponse.from(customer);
    }

    @Transactional
    public CustomerResponse update(UUID customerId, UpdateCustomerRequest request) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente não encontrado"));
        customer.setFullName(request.fullName().trim());
        customer.setPhone(request.phone());
        customer.setBirthDate(request.birthDate());
        return CustomerResponse.from(customerRepository.save(customer));
    }

    @Transactional(readOnly = true)
    public Page<CustomerResponse> listAll(Pageable pageable) {
        return customerRepository.findAll(pageable).map(CustomerResponse::from);
    }
}
