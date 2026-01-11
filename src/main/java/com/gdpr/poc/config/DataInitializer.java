package com.gdpr.poc.config;

import com.gdpr.poc.demo.Order;
import com.gdpr.poc.demo.User;
import com.gdpr.poc.model.GDPRFieldConfig;
import com.gdpr.poc.repository.GDPRFieldConfigRepository;
import com.gdpr.poc.repository.OrderRepository;
import com.gdpr.poc.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Data Initializer - Loads dummy data into H2 database on application startup.
 * This provides test data for exploring GDPR operations.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private GDPRFieldConfigRepository fieldConfigRepository;

    @Override
    public void run(String... args) throws Exception {
        logger.info("========================================");
        logger.info("Starting application data initialization");
        logger.info("========================================");

        // Create PII field configurations first
        logger.debug("Configuring PII field definitions");
        createPIIConfigurations();

        // Create test users
        logger.debug("Creating test user data");
        createUsers();

        // Create test orders
        logger.debug("Creating test order data");
        createOrders();

        logger.info("========================================");
        logger.info("Data initialization completed successfully");
        logger.info("Loaded {} users with PII data", userRepository.count());
        logger.info("Loaded {} orders with transaction data", orderRepository.count());
        logger.info("Configured {} PII fields for GDPR operations", fieldConfigRepository.findByIsPii(true).size());
        logger.info("========================================");

        logger.info("\n" +
                "========================================\n" +
                "  GDPR POC Application Started!  \n" +
                "========================================\n" +
                "API Base URL: http://localhost:8080/api/gdpr\n" +
                "H2 Console:   http://localhost:8080/h2-console\n" +
                "  JDBC URL:   jdbc:h2:mem:gdprdb\n" +
                "  Username:   sa\n" +
                "  Password:   \n" +
                "========================================\n");
    }

    private void createUsers() {
        User user1 = new User(
            "USR001",
            "Rajesh Kumar",
            "rajesh.kumar@example.com",
            "+91-9876543210",
            "A-204, Orchid Towers, Andheri West, Mumbai, Maharashtra 400053",
            "1985-03-15",
            "49.37.192.100"
        );
        user1.setAccountStatus("ACTIVE");
        user1.setLoginCount(42);

        User user2 = new User(
            "USR002",
            "Priya Sharma",
            "priya.sharma@example.com",
            "+91-9765432109",
            "B-56, Green Park Extension, New Delhi 110016",
            "1990-07-22",
            "49.37.192.101"
        );
        user2.setAccountStatus("ACTIVE");
        user2.setLoginCount(18);

        User user3 = new User(
            "USR003",
            "Amit Patel",
            "amit.patel@example.com",
            "+91-9654321098",
            "301, Brigade Gateway, Rajajinagar, Bangalore, Karnataka 560010",
            "1982-11-30",
            "49.37.192.102"
        );
        user3.setAccountStatus("PREMIUM");
        user3.setLoginCount(105);

        User user4 = new User(
            "USR004",
            "Sneha Reddy",
            "sneha.reddy@example.com",
            "+91-9543210987",
            "Flat 702, Cyber Residency, Hitech City, Hyderabad, Telangana 500081",
            "1995-01-08",
            "49.37.192.103"
        );
        user4.setAccountStatus("ACTIVE");
        user4.setLoginCount(7);

        User user5 = new User(
            "USR005",
            "Vikram Singh",
            "vikram.singh@example.com",
            "+91-9432109876",
            "12/3, Koregaon Park, Pune, Maharashtra 411001",
            "1988-05-20",
            "49.37.192.104"
        );
        user5.setAccountStatus("ACTIVE");
        user5.setLoginCount(25);

        User user6 = new User(
            "USR006",
            "Ananya Iyer",
            "ananya.iyer@example.com",
            "+91-9321098765",
            "5th Floor, DLF IT Park, Sholinganallur, Chennai, Tamil Nadu 600119",
            "1992-09-14",
            "49.37.192.105"
        );
        user6.setAccountStatus("PREMIUM");
        user6.setLoginCount(89);

        User user7 = new User(
            "USR007",
            "Rahul Gupta",
            "rahul.gupta@example.com",
            "+91-9210987654",
            "15A, Salt Lake, Sector V, Kolkata, West Bengal 700091",
            "1987-12-03",
            "49.37.192.106"
        );
        user7.setAccountStatus("ACTIVE");
        user7.setLoginCount(34);

        User user8 = new User(
            "USR008",
            "Kavya Menon",
            "kavya.menon@example.com",
            "+91-9109876543",
            "Villa 23, Marine Drive, Ernakulam, Kochi, Kerala 682031",
            "1994-06-28",
            "49.37.192.107"
        );
        user8.setAccountStatus("ACTIVE");
        user8.setLoginCount(12);

        User user9 = new User(
            "USR009",
            "Sanjay Verma",
            "sanjay.verma@example.com",
            "+91-9098765432",
            "Plot 45, Satellite Road, Ahmedabad, Gujarat 380015",
            "1980-04-17",
            "49.37.192.108"
        );
        user9.setAccountStatus("SUSPENDED");
        user9.setLoginCount(0);

        User user10 = new User(
            "USR010",
            "Divya Nair",
            "divya.nair@example.com",
            "+91-8987654321",
            "C-Block, Malviya Nagar, Jaipur, Rajasthan 302017",
            "1991-11-25",
            "49.37.192.109"
        );
        user10.setAccountStatus("ACTIVE");
        user10.setLoginCount(56);

        userRepository.save(user1);
        userRepository.save(user2);
        userRepository.save(user3);
        userRepository.save(user4);
        userRepository.save(user5);
        userRepository.save(user6);
        userRepository.save(user7);
        userRepository.save(user8);
        userRepository.save(user9);
        userRepository.save(user10);

        logger.info("✓ Created {} users", 10);
    }

    private void createOrders() {
        // Orders for Rajesh Kumar (USR001)
        Order order1 = new Order(
            "USR001",
            "ORD001",
            "A-204, Orchid Towers, Andheri West, Mumbai, Maharashtra 400053",
            "****-****-****-1234",
            "Laptop Dell XPS 15, Wireless Mouse, USB-C Hub",
            1899.99
        );
        order1.setOrderStatus("DELIVERED");

        Order order2 = new Order(
            "USR001",
            "ORD002",
            "A-204, Orchid Towers, Andheri West, Mumbai, Maharashtra 400053",
            "****-****-****-1234",
            "Monitor LG 27inch 4K, Webcam Logitech",
            749.99
        );
        order2.setOrderStatus("SHIPPED");

        // Orders for Priya Sharma (USR002)
        Order order3 = new Order(
            "USR002",
            "ORD003",
            "B-56, Green Park Extension, New Delhi 110016",
            "****-****-****-5678",
            "iPhone 15 Pro, AirPods Pro, Case",
            1349.99
        );
        order3.setOrderStatus("DELIVERED");

        // Orders for Amit Patel (USR003)
        Order order4 = new Order(
            "USR003",
            "ORD004",
            "301, Brigade Gateway, Rajajinagar, Bangalore, Karnataka 560010",
            "****-****-****-9012",
            "Gaming Chair, Standing Desk, LED Lamp",
            899.99
        );
        order4.setOrderStatus("DELIVERED");

        Order order5 = new Order(
            "USR003",
            "ORD005",
            "301, Brigade Gateway, Rajajinagar, Bangalore, Karnataka 560010",
            "****-****-****-9012",
            "Mechanical Keyboard, Gaming Mouse, Mouse Pad",
            299.99
        );
        order5.setOrderStatus("PROCESSING");

        Order order6 = new Order(
            "USR003",
            "ORD006",
            "301, Brigade Gateway, Rajajinagar, Bangalore, Karnataka 560010",
            "****-****-****-9012",
            "Samsung 49inch Ultrawide Monitor",
            1499.99
        );
        order6.setOrderStatus("PENDING");

        // Orders for Sneha Reddy (USR004)
        Order order7 = new Order(
            "USR004",
            "ORD007",
            "Flat 702, Cyber Residency, Hitech City, Hyderabad, Telangana 500081",
            "****-****-****-3456",
            "Yoga Mat, Resistance Bands, Water Bottle",
            79.99
        );
        order7.setOrderStatus("DELIVERED");

        orderRepository.save(order1);
        orderRepository.save(order2);
        orderRepository.save(order3);
        orderRepository.save(order4);
        orderRepository.save(order5);
        orderRepository.save(order6);
        orderRepository.save(order7);

        logger.info("✓ Created {} orders", 7);
    }

    private void createPIIConfigurations() {
        // Clear existing configurations to avoid duplicates on restart
        fieldConfigRepository.deleteAll();

        // USER ENTITY PII FIELDS
        // Email - CONTACT_INFO
        GDPRFieldConfig userEmail = new GDPRFieldConfig(
            "User", "email", true, "CONTACT_INFO", "System", "Initial setup"
        );
        userEmail.setExportable(true);
        userEmail.setAnonymizable(true);
        userEmail.setAnonymizationValue("***ANONYMIZED***");
        userEmail.setDescription("User's email address - primary contact method");

        // Full Name - PERSONAL_INFO
        GDPRFieldConfig userFullName = new GDPRFieldConfig(
            "User", "fullName", true, "PERSONAL_INFO", "System", "Initial setup"
        );
        userFullName.setExportable(true);
        userFullName.setAnonymizable(true);
        userFullName.setAnonymizationValue("***ANONYMIZED***");
        userFullName.setDescription("User's full legal name");

        // Phone Number - CONTACT_INFO
        GDPRFieldConfig userPhone = new GDPRFieldConfig(
            "User", "phoneNumber", true, "CONTACT_INFO", "System", "Initial setup"
        );
        userPhone.setExportable(true);
        userPhone.setAnonymizable(true);
        userPhone.setAnonymizationValue("***-***-****");
        userPhone.setDescription("User's phone number");

        // Address - CONTACT_INFO
        GDPRFieldConfig userAddress = new GDPRFieldConfig(
            "User", "address", true, "CONTACT_INFO", "System", "Initial setup"
        );
        userAddress.setExportable(true);
        userAddress.setAnonymizable(true);
        userAddress.setAnonymizationValue("***ANONYMIZED***");
        userAddress.setDescription("User's residential address");

        // Date of Birth - PERSONAL_INFO
        GDPRFieldConfig userDob = new GDPRFieldConfig(
            "User", "dateOfBirth", true, "PERSONAL_INFO", "System", "Initial setup"
        );
        userDob.setExportable(true);
        userDob.setAnonymizable(true);
        userDob.setAnonymizationValue("****-**-**");
        userDob.setDescription("User's date of birth - sensitive personal data");

        // IP Address - BEHAVIORAL
        GDPRFieldConfig userIp = new GDPRFieldConfig(
            "User", "ipAddress", true, "BEHAVIORAL", "System", "Initial setup"
        );
        userIp.setExportable(true);
        userIp.setAnonymizable(true);
        userIp.setAnonymizationValue("***.***.***.***");
        userIp.setDescription("User's last login IP address - tracking data");

        // ORDER ENTITY PII FIELDS
        // Shipping Address - CONTACT_INFO
        GDPRFieldConfig orderShippingAddress = new GDPRFieldConfig(
            "Order", "shippingAddress", true, "CONTACT_INFO", "System", "Initial setup"
        );
        orderShippingAddress.setExportable(true);
        orderShippingAddress.setAnonymizable(true);
        orderShippingAddress.setAnonymizationValue("***ANONYMIZED***");
        orderShippingAddress.setDescription("Order shipping address - delivery location");

        // Payment Method - FINANCIAL
        GDPRFieldConfig orderPayment = new GDPRFieldConfig(
            "Order", "paymentMethod", true, "FINANCIAL", "System", "Initial setup"
        );
        orderPayment.setExportable(true);
        orderPayment.setAnonymizable(true);
        orderPayment.setAnonymizationValue("****-****-****-****");
        orderPayment.setDescription("Masked payment card information");

        // Items - BEHAVIORAL (purchase history)
        GDPRFieldConfig orderItems = new GDPRFieldConfig(
            "Order", "items", true, "BEHAVIORAL", "System", "Initial setup"
        );
        orderItems.setExportable(true);
        orderItems.setAnonymizable(true);
        orderItems.setAnonymizationValue("***ANONYMIZED ITEMS***");
        orderItems.setDescription("Order items - purchase history");

        // Save all configurations
        fieldConfigRepository.save(userEmail);
        fieldConfigRepository.save(userFullName);
        fieldConfigRepository.save(userPhone);
        fieldConfigRepository.save(userAddress);
        fieldConfigRepository.save(userDob);
        fieldConfigRepository.save(userIp);
        fieldConfigRepository.save(orderShippingAddress);
        fieldConfigRepository.save(orderPayment);
        fieldConfigRepository.save(orderItems);

        logger.info("✓ Created {} PII field configurations", 9);
    }
}
