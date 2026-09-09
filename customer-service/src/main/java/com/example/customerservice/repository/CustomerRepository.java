package com.example.customerservice.repository;

import com.example.customerservice.dto.*;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.SortField;
import org.jooq.types.UInteger;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.example.customerservice.jooq.Tables.ADDRESS;
import static com.example.customerservice.jooq.Tables.CITY;
import static com.example.customerservice.jooq.Tables.COUNTRY;
import static com.example.customerservice.jooq.Tables.CUSTOMER;
import static com.example.customerservice.jooq.Tables.FILM;
import static com.example.customerservice.jooq.Tables.INVENTORY;
import static com.example.customerservice.jooq.Tables.RENTAL;

@Repository
@RequiredArgsConstructor
public class CustomerRepository {

    private final DSLContext dsl;

    public Optional<CustomerResponseDto> findCustomerById(Integer customerId) {
        return dsl.select(
                        CUSTOMER.CUSTOMER_ID,
                        CUSTOMER.STORE_ID,
                        CUSTOMER.FIRST_NAME,
                        CUSTOMER.LAST_NAME,
                        CUSTOMER.EMAIL,
                        CUSTOMER.ACTIVE,
                        CUSTOMER.CREATE_DATE,
                        ADDRESS.ADDRESS_ID,
                        ADDRESS.ADDRESS_,
                        ADDRESS.ADDRESS2,
                        ADDRESS.DISTRICT,
                        CITY.CITY_,
                        COUNTRY.COUNTRY_,
                        ADDRESS.POSTAL_CODE,
                        ADDRESS.PHONE
                )
                .from(CUSTOMER)
                .join(ADDRESS).on(CUSTOMER.ADDRESS_ID.eq(ADDRESS.ADDRESS_ID))
                .join(CITY).on(ADDRESS.CITY_ID.eq(CITY.CITY_ID))
                .join(COUNTRY).on(CITY.COUNTRY_ID.eq(COUNTRY.COUNTRY_ID))
                .where(CUSTOMER.CUSTOMER_ID.eq(UInteger.valueOf(customerId)))
                .fetchOptional(record -> {
                    var customerIdVal = record.get(CUSTOMER.CUSTOMER_ID);
                    var addressIdVal = record.get(ADDRESS.ADDRESS_ID);

                    return CustomerResponseDto.builder()
                            .customerId(customerIdVal != null ? customerIdVal.intValue() : null)
                            .storeId(record.get(CUSTOMER.STORE_ID, Integer.class))
                            .firstName(record.get(CUSTOMER.FIRST_NAME))
                            .lastName(record.get(CUSTOMER.LAST_NAME))
                            .email(record.get(CUSTOMER.EMAIL))
                            .active(Byte.valueOf((byte) 1).equals(record.get(CUSTOMER.ACTIVE)))
                            .createDate(record.get(CUSTOMER.CREATE_DATE))
                            .address(AddressDto.builder()
                                    .addressId(addressIdVal != null ? addressIdVal.intValue() : null)
                                    .address(record.get(ADDRESS.ADDRESS_))
                                    .address2(record.get(ADDRESS.ADDRESS2))
                                    .district(record.get(ADDRESS.DISTRICT))
                                    .city(record.get(CITY.CITY_))
                                    .country(record.get(COUNTRY.COUNTRY_))
                                    .postalCode(record.get(ADDRESS.POSTAL_CODE))
                                    .phone(record.get(ADDRESS.PHONE))
                                    .build())
                            .build();
                });
    }

    public boolean existsById(Integer customerId) {
        return dsl.fetchExists(
                dsl.selectOne()
                        .from(CUSTOMER)
                        .where(CUSTOMER.CUSTOMER_ID.eq(UInteger.valueOf(customerId)))
        );
    }

    public boolean cityExists(Integer cityId) {
        return dsl.fetchExists(
                dsl.selectOne()
                        .from(CITY)
                        .where(CITY.CITY_ID.eq(UInteger.valueOf(cityId)))
        );
    }

    public List<CustomerDto> findAllCustomers(int offset, int limit, Sort sort) {
        return dsl.select(
                        CUSTOMER.CUSTOMER_ID,
                        CUSTOMER.STORE_ID,
                        CUSTOMER.FIRST_NAME,
                        CUSTOMER.LAST_NAME,
                        CUSTOMER.EMAIL,
                        CUSTOMER.ACTIVE,
                        CUSTOMER.CREATE_DATE
                )
                .from(CUSTOMER)
                .orderBy(convertSortToJooq(sort))
                .limit(limit)
                .offset(offset)
                .fetch(record -> {
                    var id = record.get(CUSTOMER.CUSTOMER_ID);
                    return CustomerDto.builder()
                            .customerId(id != null ? id.intValue() : null)
                            .storeId(record.get(CUSTOMER.STORE_ID, Integer.class))
                            .firstName(record.get(CUSTOMER.FIRST_NAME))
                            .lastName(record.get(CUSTOMER.LAST_NAME))
                            .email(record.get(CUSTOMER.EMAIL))
                            .active(Byte.valueOf((byte) 1).equals(record.get(CUSTOMER.ACTIVE)))
                            .createDate(record.get(CUSTOMER.CREATE_DATE))
                            .build();
                });
    }

    public long countCustomers() {
        return dsl.selectCount()
                .from(CUSTOMER)
                .fetchSingle()
                .value1();
    }

    private List<SortField<?>> convertSortToJooq(Sort sort) {
        List<SortField<?>> sortFields = new ArrayList<>();

        if (sort.isUnsorted()) {
            sortFields.add(CUSTOMER.CUSTOMER_ID.asc());
            return sortFields;
        }

        for (Sort.Order order : sort) {
            Field<?> field = switch (order.getProperty().toLowerCase()) {
                case "customerid", "customer_id", "id" -> CUSTOMER.CUSTOMER_ID;
                case "firstname", "first_name" -> CUSTOMER.FIRST_NAME;
                case "lastname", "last_name" -> CUSTOMER.LAST_NAME;
                case "email" -> CUSTOMER.EMAIL;
                case "storeid", "store_id" -> CUSTOMER.STORE_ID;
                case "createdate", "create_date" -> CUSTOMER.CREATE_DATE;
                default -> throw new IllegalArgumentException(
                        "Invalid sort property: " + order.getProperty() +
                                ". Allowed: customerId, firstName, lastName, email, storeId, createDate"
                );
            };

            sortFields.add(order.isAscending() ? field.asc() : field.desc());
        }

        return sortFields;
    }


    public Integer insertAddress(CreateAddressRequestDto addressDto) {
        var record = dsl.insertInto(ADDRESS)
                .set(ADDRESS.ADDRESS_, addressDto.address())
                .set(ADDRESS.ADDRESS2, addressDto.address2())
                .set(ADDRESS.DISTRICT, addressDto.district())
                .set(ADDRESS.CITY_ID, UInteger.valueOf(addressDto.cityId()))
                .set(ADDRESS.POSTAL_CODE, addressDto.postalCode())
                .set(ADDRESS.PHONE, addressDto.phone())
                .set(ADDRESS.LAST_UPDATE, LocalDateTime.now())
                .returningResult(ADDRESS.ADDRESS_ID)
                .fetchOne();

        return record != null && record.value1() != null ? record.value1().intValue() : null;
    }


    public Integer insertCustomer(CreateCustomerRequestDto customerDto, Integer addressId) {
        var record = dsl.insertInto(CUSTOMER)
                .set(CUSTOMER.STORE_ID, UInteger.valueOf(customerDto.storeId()))
                .set(CUSTOMER.FIRST_NAME, customerDto.firstName().toUpperCase())
                .set(CUSTOMER.LAST_NAME, customerDto.lastName().toUpperCase())
                .set(CUSTOMER.EMAIL, customerDto.email())
                .set(CUSTOMER.ADDRESS_ID, UInteger.valueOf(addressId))
                .set(CUSTOMER.ACTIVE, (byte) 1)
                .set(CUSTOMER.CREATE_DATE, LocalDateTime.now())
                .set(CUSTOMER.LAST_UPDATE, LocalDateTime.now())
                .returningResult(CUSTOMER.CUSTOMER_ID)
                .fetchOne();

        return record != null && record.value1() != null ? record.value1().intValue() : null;
    }


    public List<ActiveRentalDto> findActiveRentalsByCustomerId(Integer customerId) {
        return dsl.select(
                        RENTAL.RENTAL_ID,
                        RENTAL.RENTAL_DATE,
                        RENTAL.INVENTORY_ID,
                        FILM.FILM_ID,
                        FILM.TITLE,
                        RENTAL.RETURN_DATE
                )
                .from(RENTAL)
                .join(INVENTORY).on(RENTAL.INVENTORY_ID.eq(INVENTORY.INVENTORY_ID))
                .join(FILM).on(INVENTORY.FILM_ID.eq(FILM.FILM_ID))
                .where(RENTAL.CUSTOMER_ID.eq(UInteger.valueOf(customerId)))
                .and(RENTAL.RETURN_DATE.isNull())
                .orderBy(RENTAL.RENTAL_DATE.desc())
                .fetch(record -> {
                    var rentalIdVal = record.get(RENTAL.RENTAL_ID);
                    var inventoryIdVal = record.get(RENTAL.INVENTORY_ID);
                    var filmIdVal = record.get(FILM.FILM_ID);

                    return ActiveRentalDto.builder()
                            .rentalId(rentalIdVal != null ? rentalIdVal.intValue() : null)
                            .rentalDate(record.get(RENTAL.RENTAL_DATE))
                            .inventoryId(inventoryIdVal != null ? inventoryIdVal.intValue() : null)
                            .filmId(filmIdVal != null ? filmIdVal.intValue() : null)
                            .filmTitle(record.get(FILM.TITLE))
                            .returnDate(record.get(RENTAL.RETURN_DATE))
                            .build();
                });
    }
}