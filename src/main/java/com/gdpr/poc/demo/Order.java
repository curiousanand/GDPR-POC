package com.gdpr.poc.demo;

import com.gdpr.poc.annotations.DataCategory;
import com.gdpr.poc.annotations.GDPRData;
import com.gdpr.poc.annotations.GDPREntity;
import com.gdpr.poc.annotations.GDPRSubject;

import javax.persistence.*;

/**
 * Sample Order entity demonstrating GDPR annotations + JPA for transaction data.
 */
@Entity
@Table(name = "orders")
@GDPREntity(description = "Customer order information", requiresConsent = true)
public class Order {

    @Id
    @Column(name = "order_id", unique = true, nullable = false)
    private String orderId;

    @GDPRSubject
    @Column(name = "user_id", nullable = false)
    private String userId;

    @GDPRData(
        category = DataCategory.CONTACT,
        exportable = true,
        anonymizable = true,
        description = "Shipping address"
    )
    private String shippingAddress;

    @GDPRData(
        category = DataCategory.FINANCIAL,
        exportable = true,
        anonymizable = true,
        anonymizationValue = "****-****-****-0000",
        description = "Payment card (last 4 digits)"
    )
    private String paymentMethod;

    @GDPRData(
        category = DataCategory.BEHAVIORAL,
        exportable = true,
        anonymizable = false,
        description = "Items ordered"
    )
    private String items;

    // Non-GDPR fields
    @Column(name = "total_amount")
    private double totalAmount;

    @Column(name = "order_status")
    private String orderStatus;

    // Default constructor required by JPA
    public Order() {
    }

    public Order(String userId, String orderId, String shippingAddress,
                 String paymentMethod, String items, double totalAmount) {
        this.userId = userId;
        this.orderId = orderId;
        this.shippingAddress = shippingAddress;
        this.paymentMethod = paymentMethod;
        this.items = items;
        this.totalAmount = totalAmount;
        this.orderStatus = "PENDING";
    }

    // Getters and Setters

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public String getShippingAddress() {
        return shippingAddress;
    }

    public void setShippingAddress(String shippingAddress) {
        this.shippingAddress = shippingAddress;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getItems() {
        return items;
    }

    public void setItems(String items) {
        this.items = items;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(double totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getOrderStatus() {
        return orderStatus;
    }

    public void setOrderStatus(String orderStatus) {
        this.orderStatus = orderStatus;
    }

    /**
     * toString with PII masked for security.
     * NEVER log PII data in plain text!
     *
     * GDPR Article 32: Security of processing - minimize exposure of personal data
     */
    @Override
    public String toString() {
        return "Order{" +
                "userId='" + userId + '\'' +
                ", orderId='" + orderId + '\'' +
                ", shippingAddress='" + maskAddress(shippingAddress) + '\'' +
                ", paymentMethod='" + maskPayment(paymentMethod) + '\'' +
                ", items='" + maskItems(items) + '\'' +
                ", totalAmount=" + totalAmount +
                ", orderStatus='" + orderStatus + '\'' +
                '}';
    }

    // Helper methods to mask PII in toString()
    private String maskAddress(String address) {
        if (address == null || address.length() <= 10) {
            return "***MASKED ADDRESS***";
        }
        // Show only last few characters to help with debugging
        return "***" + address.substring(address.length() - 10);
    }

    private String maskPayment(String payment) {
        if (payment == null) {
            return "****-****-****-****";
        }
        // Payment is already masked in database, but ensure it in logs
        if (payment.contains("****")) {
            return payment; // Already masked
        }
        return "****-****-****-" + (payment.length() >= 4 ? payment.substring(payment.length() - 4) : "****");
    }

    private String maskItems(String items) {
        if (items == null || items.length() <= 20) {
            return "***ITEMS***";
        }
        // Show abbreviated version for debugging without full details
        return items.substring(0, 20) + "... [" + items.split(",").length + " items]";
    }
}
