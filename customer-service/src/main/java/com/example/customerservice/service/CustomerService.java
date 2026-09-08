package com.example.customerservice.service;

import com.example.customerservice.dto.ActiveRentalDto;
import com.example.customerservice.dto.CreateCustomerRequestDto;
import com.example.customerservice.dto.CustomerResponseDto;
import com.example.customerservice.exception.ResourceNotFoundException;
import com.example.customerservice.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository customerRepository;

    @Transactional(readOnly = true)
    public CustomerResponseDto getCustomerById(Integer customerId) {
        log.info("Fetching customer with ID: {}", customerId);
        return customerRepository.findCustomerById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer with ID " + customerId + " was not found"));
    }

    @Transactional
    public CustomerResponseDto createCustomer(CreateCustomerRequestDto requestDto) {
        log.info("Creating customer: {} {}", requestDto.firstName(), requestDto.lastName());

        // Validate that city exists
        if (!customerRepository.cityExists(requestDto.address().cityId())) {
            throw new ResourceNotFoundException("City with ID " + requestDto.address().cityId() + " was not found");
        }

        // 1. Insert Address
        Integer addressId = customerRepository.insertAddress(requestDto.address());

        // 2. Insert Customer
        Integer customerId = customerRepository.insertCustomer(requestDto, addressId);

        log.info("Customer successfully created with ID: {}", customerId);

        // Fetch full populated response
        return customerRepository.findCustomerById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Created customer with ID " + customerId + " could not be retrieved"));
    }

    @Transactional(readOnly = true)
    public List<ActiveRentalDto> getActiveRentalsByCustomerId(Integer customerId) {
        log.info("Fetching active rentals for customer ID: {}", customerId);

        if (!customerRepository.existsById(customerId)) {
            throw new ResourceNotFoundException("Customer with ID " + customerId + " was not found");
        }

        return customerRepository.findActiveRentalsByCustomerId(customerId);
    }
}
