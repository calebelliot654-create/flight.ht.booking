package com.flightht.bookings.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "bookings")
public class Booking {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private String type;
    @Column(nullable = false) private String customerEmail;
    private String customerName;
    private String phone;
    @Column(length = 2000) private String notes;
    @Column(nullable = false) private String summary;
    @Column(nullable = false) private String status = "REQUESTED";
    @Column(nullable = false) private Instant createdAt = Instant.now();
    // Set only by trusted server-side booking/pricing logic, never from browser input.
    private Long amountMinor;
    private String currency;
    private String paymentReference;
    @Column(nullable = false) private String paymentStatus = "UNPAID";
    public Booking() {}
    public Booking(String type, String customerEmail, String summary, String customerName, String phone, String notes) { this.type=type; this.customerEmail=customerEmail; this.summary=summary; this.customerName=customerName; this.phone=phone; this.notes=notes; }
    public Long getId(){return id;} public String getType(){return type;} public String getCustomerEmail(){return customerEmail;}
    public String getSummary(){return summary;} public String getCustomerName(){return customerName;} public String getPhone(){return phone;} public String getNotes(){return notes;} public String getStatus(){return status;} public Instant getCreatedAt(){return createdAt;}
    public Long getAmountMinor(){return amountMinor;} public String getCurrency(){return currency;}
    public String getPaymentReference(){return paymentReference;} public String getPaymentStatus(){return paymentStatus;}
    public void setAmountMinor(Long amountMinor){this.amountMinor=amountMinor;}
    public void setCurrency(String currency){this.currency=currency;}
    public void setPaymentReference(String paymentReference){this.paymentReference=paymentReference;}
    public void setPaymentStatus(String paymentStatus){this.paymentStatus=paymentStatus;}
    public void setStatus(String status){this.status=status;}
}
