package dev.bookshop.domain;

import jakarta.persistence.*;

@Entity
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "customer_gen")
    @SequenceGenerator(name = "customer_gen", sequenceName = "customer_seq", allocationSize = 50)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Convert(converter = LowerCaseConverter.class)
    @Column(nullable = false, unique = true)
    private String email;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "postalCode", column = @Column(name = "postal_code"))
    })
    private Address address;

    protected Customer() { }

    public Customer(String name, String email, Address address) {
        this.name = name;
        this.email = email;
        this.address = address;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public Address getAddress() { return address; }
}
