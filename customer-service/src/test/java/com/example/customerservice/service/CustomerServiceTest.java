package com.example.customerservice.service;

import com.example.customerservice.client.RentalClient;
import com.example.customerservice.client.dto.RentalItemResponse;
import com.example.customerservice.dto.ActiveRentalDto;
import com.example.customerservice.dto.AddressDto;
import com.example.customerservice.dto.CreateAddressRequestDto;
import com.example.customerservice.dto.CreateCustomerRequestDto;
import com.example.customerservice.dto.CustomerDto;
import com.example.customerservice.dto.CustomerResponseDto;
import com.example.customerservice.dto.PagedResponse;
import com.example.customerservice.exception.ResourceNotFoundException;
import com.example.customerservice.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private RentalClient rentalClient;

    @InjectMocks
    private CustomerService customerService;

    // ==========================================
    // getAllCustomers Tests
    // ==========================================

    @Test
    void getAllCustomers_WithValidPageable_ReturnsPagedResponse() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 20, Sort.by("lastName").ascending());
        long totalCount = 45L;

        List<CustomerDto> customers = List.of(
                CustomerDto.builder()
                        .customerId(1)
                        .storeId(1)
                        .firstName("John")
                        .lastName("Doe")
                        .email("john.doe@example.com")
                        .active(true)
                        .createDate(LocalDateTime.now())
                        .build(),
                CustomerDto.builder()
                        .customerId(2)
                        .storeId(1)
                        .firstName("Jane")
                        .lastName("Smith")
                        .email("jane.smith@example.com")
                        .active(true)
                        .createDate(LocalDateTime.now())
                        .build()
        );

        when(customerRepository.findAllCustomers(0, 20, pageable.getSort())).thenReturn(customers);
        when(customerRepository.countCustomers()).thenReturn(totalCount);

        // Act
        PagedResponse<CustomerDto> result = customerService.getAllCustomers(pageable);

        // Assert
        assertNotNull(result);
        assertEquals(2, result.data().size());
        assertEquals(1, result.pagination().page());          // 1-based index (0 + 1)
        assertEquals(20, result.pagination().size());
        assertEquals(totalCount, result.pagination().total());
        assertEquals(3, result.pagination().totalPages());    // ceil(45 / 20) = 3

        verify(customerRepository).findAllCustomers(0, 20, pageable.getSort());
        verify(customerRepository).countCustomers();
    }

    @Test
    void getAllCustomers_WithPage2Size10_CalculatesCorrectOffset() {
        // Arrange
        Pageable pageable = PageRequest.of(2, 10, Sort.by("customerId").ascending());
        long totalCount = 25L;

        List<CustomerDto> customers = List.of(
                CustomerDto.builder()
                        .customerId(21)
                        .storeId(1)
                        .firstName("Alice")
                        .lastName("Brown")
                        .email("alice@example.com")
                        .active(true)
                        .createDate(LocalDateTime.now())
                        .build()
        );

        when(customerRepository.findAllCustomers(20, 10, pageable.getSort())).thenReturn(customers);
        when(customerRepository.countCustomers()).thenReturn(totalCount);

        // Act
        PagedResponse<CustomerDto> result = customerService.getAllCustomers(pageable);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.data().size());
        assertEquals(3, result.pagination().page());          // 1-based index (2 + 1)
        assertEquals(10, result.pagination().size());
        assertEquals(totalCount, result.pagination().total());
        assertEquals(3, result.pagination().totalPages());

        verify(customerRepository).findAllCustomers(20, 10, pageable.getSort());
        verify(customerRepository).countCustomers();
    }

    @Test
    void getAllCustomers_WhenNoCustomers_ReturnsEmptyPagedResponse() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 20);

        when(customerRepository.findAllCustomers(0, 20, pageable.getSort())).thenReturn(List.of());
        when(customerRepository.countCustomers()).thenReturn(0L);

        // Act
        PagedResponse<CustomerDto> result = customerService.getAllCustomers(pageable);

        // Assert
        assertNotNull(result);
        assertTrue(result.data().isEmpty());
        assertEquals(0L, result.pagination().total());
        assertEquals(0, result.pagination().totalPages());

        verify(customerRepository).findAllCustomers(0, 20, pageable.getSort());
        verify(customerRepository).countCustomers();
    }

    // ==========================================
    // getCustomerById Tests
    // ==========================================

    @Test
    void getCustomerById_WithExistingId_ReturnsCustomer() {
        // Arrange
        Integer customerId = 1;
        AddressDto addressDto = AddressDto.builder()
                .addressId(10)
                .address("123 Main St")
                .address2("Apt 4B")
                .district("Downtown")
                .city("Springfield")
                .country("United States")
                .postalCode("12345")
                .phone("555-1234")
                .build();

        CustomerResponseDto expectedDto = CustomerResponseDto.builder()
                .customerId(customerId)
                .storeId(1)
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .active(true)
                .createDate(LocalDateTime.of(2026, 1, 15, 10, 0))
                .address(addressDto)
                .build();

        when(customerRepository.findCustomerById(customerId)).thenReturn(Optional.of(expectedDto));

        // Act
        CustomerResponseDto result = customerService.getCustomerById(customerId);

        // Assert
        assertNotNull(result);
        assertEquals(customerId, result.customerId());
        assertEquals("John", result.firstName());
        assertEquals("Doe", result.lastName());
        assertEquals("john.doe@example.com", result.email());
        assertTrue(result.active());
        assertNotNull(result.address());
        assertEquals("123 Main St", result.address().address());
        assertEquals("Apt 4B", result.address().address2());
        assertEquals("Downtown", result.address().district());
        assertEquals("Springfield", result.address().city());
        assertEquals("United States", result.address().country());

        verify(customerRepository).findCustomerById(customerId);
    }

    @Test
    void getCustomerById_WithNonExistentId_ThrowsResourceNotFoundException() {
        // Arrange
        Integer customerId = 999;
        when(customerRepository.findCustomerById(customerId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> customerService.getCustomerById(customerId)
        );

        assertEquals("Customer with ID 999 was not found", exception.getMessage());
        verify(customerRepository).findCustomerById(customerId);
    }

    // ==========================================
    // createCustomer Tests
    // ==========================================

    @Test
    void createCustomer_WhenCityExists_CreatesAddressAndCustomerSuccessfully() {
        // Arrange
        CreateAddressRequestDto addressRequest = CreateAddressRequestDto.builder()
                .address("123 Main St")
                .address2("Apt 4B")
                .district("Downtown")
                .cityId(1)
                .postalCode("12345")
                .phone("555-1234")
                .build();

        CreateCustomerRequestDto requestDto = CreateCustomerRequestDto.builder()
                .storeId(1)
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .address(addressRequest)
                .build();

        Integer createdAddressId = 10;
        Integer createdCustomerId = 100;

        AddressDto addressDto = AddressDto.builder()
                .addressId(createdAddressId)
                .address("123 Main St")
                .address2("Apt 4B")
                .district("Downtown")
                .city("Springfield")
                .country("United States")
                .postalCode("12345")
                .phone("555-1234")
                .build();

        CustomerResponseDto expectedResponse = CustomerResponseDto.builder()
                .customerId(createdCustomerId)
                .storeId(1)
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .active(true)
                .createDate(LocalDateTime.of(2026, 1, 15, 10, 0))
                .address(addressDto)
                .build();

        when(customerRepository.cityExists(1)).thenReturn(true);
        when(customerRepository.insertAddress(addressRequest)).thenReturn(createdAddressId);
        when(customerRepository.insertCustomer(requestDto, createdAddressId)).thenReturn(createdCustomerId);
        when(customerRepository.findCustomerById(createdCustomerId)).thenReturn(Optional.of(expectedResponse));

        // Act
        CustomerResponseDto result = customerService.createCustomer(requestDto);

        // Assert
        assertNotNull(result);
        assertEquals(createdCustomerId, result.customerId());
        assertEquals("John", result.firstName());
        assertEquals("Doe", result.lastName());
        assertEquals("john.doe@example.com", result.email());
        assertNotNull(result.address());
        assertEquals("123 Main St", result.address().address());

        verify(customerRepository).cityExists(1);
        verify(customerRepository).insertAddress(addressRequest);
        verify(customerRepository).insertCustomer(requestDto, createdAddressId);
        verify(customerRepository).findCustomerById(createdCustomerId);
    }

    @Test
    void createCustomer_WhenCityDoesNotExist_ThrowsResourceNotFoundException() {
        // Arrange
        CreateAddressRequestDto addressRequest = CreateAddressRequestDto.builder()
                .address("123 Main St")
                .district("Downtown")
                .cityId(99)
                .postalCode("12345")
                .phone("555-1234")
                .build();

        CreateCustomerRequestDto requestDto = CreateCustomerRequestDto.builder()
                .storeId(1)
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .address(addressRequest)
                .build();

        when(customerRepository.cityExists(99)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> customerService.createCustomer(requestDto)
        );

        assertEquals("City with ID 99 was not found", exception.getMessage());
        verify(customerRepository).cityExists(99);
        verify(customerRepository, never()).insertAddress(any());
        verify(customerRepository, never()).insertCustomer(any(), anyInt());
    }

    @Test
    void createCustomer_WhenCreatedCustomerNotFoundAfterInsert_ThrowsResourceNotFoundException() {
        // Arrange
        CreateAddressRequestDto addressRequest = CreateAddressRequestDto.builder()
                .address("123 Main St")
                .district("Downtown")
                .cityId(1)
                .postalCode("12345")
                .phone("555-1234")
                .build();

        CreateCustomerRequestDto requestDto = CreateCustomerRequestDto.builder()
                .storeId(1)
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .address(addressRequest)
                .build();

        Integer createdAddressId = 10;
        Integer createdCustomerId = 100;

        when(customerRepository.cityExists(1)).thenReturn(true);
        when(customerRepository.insertAddress(addressRequest)).thenReturn(createdAddressId);
        when(customerRepository.insertCustomer(requestDto, createdAddressId)).thenReturn(createdCustomerId);
        when(customerRepository.findCustomerById(createdCustomerId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> customerService.createCustomer(requestDto)
        );

        assertEquals("Customer with ID 100 was not found", exception.getMessage());
        verify(customerRepository).cityExists(1);
        verify(customerRepository).insertAddress(addressRequest);
        verify(customerRepository).insertCustomer(requestDto, createdAddressId);
        verify(customerRepository).findCustomerById(createdCustomerId);
    }

    // ==========================================
    // getActiveRentalsByCustomerId Tests
    // ==========================================

    @Test
    void getActiveRentalsByCustomerId_WhenCustomerExists_FiltersAndReturnsOnlyActiveRentals() {
        // Arrange
        Integer customerId = 1;
        LocalDateTime now = LocalDateTime.now();

        RentalItemResponse activeRental1 = RentalItemResponse.builder()
                .rentalId(101L)
                .rentalDate(now.minusDays(2))
                .inventoryId(1L)
                .customerId(1L)
                .staffId(1L)
                .filmId(10L)
                .filmTitle("Movie A")
                .returnDate(null) // Active
                .build();

        RentalItemResponse returnedRental = RentalItemResponse.builder()
                .rentalId(102L)
                .rentalDate(now.minusDays(5))
                .inventoryId(2L)
                .customerId(1L)
                .staffId(1L)
                .filmId(20L)
                .filmTitle("Movie B")
                .returnDate(now.minusDays(1)) // Returned
                .build();

        RentalItemResponse activeRental2 = RentalItemResponse.builder()
                .rentalId(103L)
                .rentalDate(now.minusHours(3))
                .inventoryId(3L)
                .customerId(1L)
                .staffId(1L)
                .filmId(30L)
                .filmTitle("Movie C")
                .returnDate(null) // Active
                .build();

        when(customerRepository.existsById(customerId)).thenReturn(true);
        when(rentalClient.getRentalsByCustomerId(customerId))
                .thenReturn(List.of(activeRental1, returnedRental, activeRental2));

        // Act
        List<ActiveRentalDto> result = customerService.getActiveRentalsByCustomerId(customerId);

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals(101L, result.get(0).rentalId());
        assertEquals(1L, result.get(0).inventoryId());
        assertEquals(10L, result.get(0).filmId());
        assertEquals("Movie A", result.get(0).filmTitle());
        assertNull(result.get(0).returnDate());
        assertEquals(103L, result.get(1).rentalId());
        assertEquals(3L, result.get(1).inventoryId());
        assertEquals(30L, result.get(1).filmId());
        assertEquals("Movie C", result.get(1).filmTitle());
        assertNull(result.get(1).returnDate());

        verify(customerRepository).existsById(customerId);
        verify(rentalClient).getRentalsByCustomerId(customerId);
    }

    @Test
    void getActiveRentalsByCustomerId_WhenCustomerHasNoRentals_ReturnsEmptyList() {
        // Arrange
        Integer customerId = 2;
        when(customerRepository.existsById(customerId)).thenReturn(true);
        when(rentalClient.getRentalsByCustomerId(customerId)).thenReturn(Collections.emptyList());

        // Act
        List<ActiveRentalDto> result = customerService.getActiveRentalsByCustomerId(customerId);

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(customerRepository).existsById(customerId);
        verify(rentalClient).getRentalsByCustomerId(customerId);
    }

    @Test
    void getActiveRentalsByCustomerId_WhenCustomerDoesNotExist_ThrowsResourceNotFoundException() {
        // Arrange
        Integer customerId = 999;
        when(customerRepository.existsById(customerId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> customerService.getActiveRentalsByCustomerId(customerId)
        );

        assertEquals("Customer with ID 999 was not found", exception.getMessage());
        verify(customerRepository).existsById(customerId);
        verifyNoInteractions(rentalClient);
    }
}