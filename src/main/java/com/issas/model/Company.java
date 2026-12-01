package com.issas.model;

/** An audited entity: a site, a subsidiary or a business unit of the organisation. */
public class Company {
    public Long id;
    public String name, sector, city, contact, email, status;
    public int employees;

    public Company(Long id, String name, String sector, String city, int employees,
                   String contact, String email, String status) {
        this.id = id; this.name = name; this.sector = sector; this.city = city;
        this.employees = employees; this.contact = contact; this.email = email; this.status = status;
    }
}
