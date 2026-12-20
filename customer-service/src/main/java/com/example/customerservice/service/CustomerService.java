package com.example.customerservice.service;

import com.example.customerservice.client.RentalClient;
import com.example.customerservice.dto.*;
import com.example.customerservice.exception.ResourceNotFoundException;
import com.example.customerservice.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final RentalClient rentalClient;

    public PagedResponse<CustomerDto> getAllCustomers(Pageable pageable) {
        int offset = (int) pageable.getOffset();
        int limit = pageable.getPageSize();

        List<CustomerDto> customers = customerRepository.findAllCustomers(offset, limit, pageable.getSort());
        long totalElements = customerRepository.countCustomers();
        int totalPages = (int) Math.ceil((double) totalElements / pageable.getPageSize());

        PagedResponse.PaginationMetadata pagination = new PagedResponse.PaginationMetadata(
                pageable.getPageNumber() + 1,
                pageable.getPageSize(),
                totalElements,
                totalPages
        );

        return new PagedResponse<>(customers, pagination);
    }

    public CustomerResponseDto getCustomerById(Integer id) {
        return customerRepository.findCustomerById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer with ID " + id + " was not found"));
    }

    @Transactional
    public CustomerResponseDto createCustomer(CreateCustomerRequestDto requestDto) {
        if (!customerRepository.cityExists(requestDto.address().cityId())) {
            throw new ResourceNotFoundException("City with ID " + requestDto.address().cityId() + " was not found");
        }

        Integer addressId = customerRepository.insertAddress(requestDto.address());
        Integer customerId = customerRepository.insertCustomer(requestDto, addressId);

        return getCustomerById(customerId);
    }

    public List<ActiveRentalDto> getActiveRentalsByCustomerId(Integer customerId) {
        if (!customerRepository.existsById(customerId)) {
            throw new ResourceNotFoundException("Customer with ID " + customerId + " was not found");
        }

        return rentalClient.getRentalsByCustomerId(customerId).stream()
                .filter(rental -> rental.returnDate() == null)
                .map(rental -> ActiveRentalDto.builder()
                        .rentalId(rental.rentalId())
                        .rentalDate(rental.rentalDate())
                        .inventoryId(rental.inventoryId() != null ? rental.inventoryId().intValue() : null)
                        .filmId(null)
                        .filmTitle(null)
                        .returnDate(rental.returnDate())
                        .build())
                .toList();
    }
}