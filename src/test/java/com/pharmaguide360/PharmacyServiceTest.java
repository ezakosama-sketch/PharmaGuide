package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.exceptions.InsufficientStockException;
import com.pharmaguide360.exceptions.MedicineNotFoundException;
import com.pharmaguide360.exceptions.UserNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.payment.CashPayment;
import com.pharmaguide360.payment.ElectronicPayment;
import com.pharmaguide360.payment.PaymentResult;
import com.pharmaguide360.payment.PaymentStrategy;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.OrderStatus;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.services.MedicineService;
import com.pharmaguide360.services.PharmacyService;
import com.pharmaguide360.services.UserService;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Patient;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PharmacyServiceTest {
    private Database db;
    private PharmacyService service;
    private Patient patient;
    private Pharmacy pharmacy;
    private Medicine para;
    private Medicine ibu;

    @BeforeEach
    void setUp() {
        db = new Database();
        UserService users = new UserService(db);
        MedicineService medicines = new MedicineService(db);
        service = new PharmacyService(db);
        patient = users.registerPatient("Alex", "alex@test.com", "Secret123", "+10000000001",
                LocalDate.of(1990, 1, 1), "Female", "1 Test Street");
        para = medicines.addMedicine("ParaTest", "", "", List.of("Paracetamol"), null, null, null);
        ibu = medicines.addMedicine("IbuTest", "", "", List.of("Ibuprofen"), null, null, null);
        pharmacy = service.addPharmacy("Test Pharmacy", "5 Test Road", "+10000000100");
        service.updateInventory(pharmacy.getPharmacyId(), para.getMedicineId(), 10, new BigDecimal("3.50"), 2);
        service.updateInventory(pharmacy.getPharmacyId(), ibu.getMedicineId(), 3, new BigDecimal("5.25"), 3);
    }

    private Map<Integer, Integer> cart(int paraQty, int ibuQty) {
        Map<Integer, Integer> map = new LinkedHashMap<>();
        if (paraQty > 0) {
            map.put(para.getMedicineId(), paraQty);
        }
        if (ibuQty > 0) {
            map.put(ibu.getMedicineId(), ibuQty);
        }
        return map;
    }

    private int stock(Medicine m) {
        return pharmacy.searchMedicine(m.getMedicineId()).orElseThrow().getQuantity();
    }

    @Test
    void inventoryItemRejectsNegativeStockAndInvalidPrice() {
        InventoryItem item = pharmacy.searchMedicine(para.getMedicineId()).orElseThrow();
        assertThrows(ValidationException.class, () -> item.updateQuantity(-1));
        assertThrows(ValidationException.class, () -> item.updatePrice(BigDecimal.ZERO));
        assertThrows(ValidationException.class, () -> item.updatePrice(new BigDecimal("-1")));
        assertThrows(InsufficientStockException.class, () -> item.decreaseQuantity(11));
        assertEquals(10, item.getQuantity(), "failed decrease leaves the stock unchanged");
        item.decreaseQuantity(10);
        assertFalse(item.isAvailable());
        item.increaseQuantity(4);
        assertTrue(item.isAvailable());
    }

    @Test
    void updateInventoryCreatesAndUpdatesLines() {
        InventoryItem updated = service.updateInventory(pharmacy.getPharmacyId(), para.getMedicineId(), 25,
                new BigDecimal("4.00"), 5);
        assertEquals(25, updated.getQuantity());
        assertEquals(new BigDecimal("4.00"), updated.getPrice());
        assertEquals(2, pharmacy.getInventory().size(), "no duplicate line is created");
        assertThrows(MedicineNotFoundException.class,
                () -> service.updateInventory(pharmacy.getPharmacyId(), 999, 1, BigDecimal.ONE, 0));
        assertThrows(ValidationException.class,
                () -> service.updateInventory(pharmacy.getPharmacyId(), para.getMedicineId(), -5, BigDecimal.ONE, 0));
    }

    @Test
    void lowStockIsReported() {
        List<InventoryItem> low = service.getLowStockItems(pharmacy.getPharmacyId());
        assertEquals(1, low.size());
        assertEquals(ibu.getMedicineId(), low.get(0).getMedicineId());
        assertTrue(low.get(0).isLowStock());
    }

    @Test
    void availabilityAndSearch() {
        int pid = pharmacy.getPharmacyId();
        assertTrue(service.checkMedicineAvailability(pid, para.getMedicineId(), 10));
        assertFalse(service.checkMedicineAvailability(pid, para.getMedicineId(), 11));
        assertFalse(service.checkMedicineAvailability(pid, 999, 1));
        assertThrows(ValidationException.class, () -> service.checkMedicineAvailability(pid, para.getMedicineId(), 0));
        assertEquals(1, service.searchMedicineInPharmacy(pid, "ibuprofen").size());
        assertEquals(1, service.searchPharmacy("test road").size());
        assertEquals(1, service.findPharmaciesWithMedicine(para.getMedicineId()).size());
        assertThrows(ValidationException.class, () -> service.getPharmacyById(99));
    }

    @Test
    void orderTotalIsCalculatedWithBigDecimal() {
        Order order = service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(3, 2));
        assertEquals(new BigDecimal("21.00"), order.getTotalAmount());
        assertEquals(new BigDecimal("21.00"), service.calculateOrderTotal(order));
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(10, stock(para), "stock is not deducted when the order is created");
    }

    @Test
    void totalsAreExactForAwkwardPrices() {
        service.updateInventory(pharmacy.getPharmacyId(), para.getMedicineId(), 100, new BigDecimal("0.10"), 1);
        Order order = service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(3, 0));
        assertEquals(new BigDecimal("0.30"), order.getTotalAmount());
    }

    @Test
    void orderingMoreThanAvailableIsRejected() {
        assertThrows(InsufficientStockException.class,
                () -> service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(11, 0)));
        InsufficientStockException ex = assertThrows(InsufficientStockException.class,
                () -> service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(1, 4)));
        assertEquals(3, ex.getAvailable());
        assertEquals(4, ex.getRequested());
        assertTrue(service.getAllOrders().isEmpty(), "failed orders are not stored");
    }

    @Test
    void invalidOrdersAreRejected() {
        int pid = pharmacy.getPharmacyId();
        assertThrows(ValidationException.class, () -> service.createOrder(patient.getId(), pid, Map.of()));
        assertThrows(ValidationException.class, () -> service.createOrder(patient.getId(), pid, Map.of(para.getMedicineId(), 0)));
        assertThrows(ValidationException.class, () -> service.createOrder(patient.getId(), pid, Map.of(para.getMedicineId(), -2)));
        assertThrows(MedicineNotFoundException.class, () -> service.createOrder(patient.getId(), pid, Map.of(999, 1)));
        assertThrows(UserNotFoundException.class, () -> service.createOrder(999, pid, cart(1, 0)));
        assertThrows(ValidationException.class, () -> service.createOrder(patient.getId(), 999, cart(1, 0)));
        Pharmacy empty = service.addPharmacy("Empty", "Nowhere 1", "+10000000200");
        assertThrows(MedicineNotFoundException.class,
                () -> service.createOrder(patient.getId(), empty.getPharmacyId(), cart(1, 0)));
    }

    @Test
    void fullWorkflowDeductsStockOnlyAfterSuccessfulPayment() {
        Order order = service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(4, 1));
        service.confirmOrder(order.getOrderId());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(10, stock(para));

        PaymentResult result = service.processPayment(order.getOrderId(), new CashPayment(new BigDecimal("20.00")));
        assertTrue(result.isSuccess());
        assertEquals(new BigDecimal("19.25"), result.getAmountCharged());
        assertEquals(new BigDecimal("0.75"), result.getChange());
        assertEquals(OrderStatus.PROCESSING, order.getStatus());
        assertTrue(order.isPaid());
        assertEquals("CASH", order.getPaymentMethod());
        assertEquals(6, stock(para));
        assertEquals(2, stock(ibu));

        service.completeOrder(order.getOrderId());
        assertEquals(OrderStatus.COMPLETED, order.getStatus());
    }

    @Test
    void failedPaymentChangesNothing() {
        Order order = service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(2, 0));
        service.confirmOrder(order.getOrderId());
        PaymentResult low = service.processPayment(order.getOrderId(), new CashPayment(new BigDecimal("1.00")));
        assertFalse(low.isSuccess());
        PaymentResult declined = service.processPayment(order.getOrderId(),
                new ElectronicPayment("Alex Patient", "4000 0000 0000 0000"));
        assertFalse(declined.isSuccess());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertFalse(order.isPaid());
        assertEquals(10, stock(para));
    }

    @Test
    void electronicPaymentWorksAndOnlyKeepsLastFourDigits() {
        Order order = service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(1, 0));
        service.confirmOrder(order.getOrderId());
        PaymentStrategy card = new ElectronicPayment("Alex Patient", "4242 4242 4242 4242");
        PaymentResult result = service.processPayment(order.getOrderId(), card);
        assertTrue(result.isSuccess());
        assertTrue(result.getMessage().contains("4242") && !result.getMessage().contains("4242 4242 4242 4242"));
        assertEquals("ELECTRONIC", card.getMethodName());
        assertNotNull(result.getReference());
        assertEquals(BigDecimal.ZERO.setScale(2), result.getChange());
        assertThrows(ValidationException.class, () -> new ElectronicPayment("A", "12ab"));
        assertThrows(ValidationException.class, () -> new CashPayment(new BigDecimal("-1")));
    }

    @Test
    void invalidOrderTransitionsAreRejected() {
        Order order = service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(1, 0));
        int id = order.getOrderId();
        assertThrows(ValidationException.class, () -> service.processPayment(id, new CashPayment(BigDecimal.TEN)),
                "unconfirmed order cannot be paid");
        assertThrows(ValidationException.class, () -> service.completeOrder(id));
        service.confirmOrder(id);
        assertThrows(ValidationException.class, () -> service.confirmOrder(id), "no double confirmation");
        service.processPayment(id, new CashPayment(BigDecimal.TEN));
        assertThrows(ValidationException.class, () -> service.cancelOrder(id), "paid order cannot be cancelled");
        assertThrows(ValidationException.class, () -> service.processPayment(id, new CashPayment(BigDecimal.TEN)),
                "no double payment");
        assertEquals(9, stock(para), "stock deducted exactly once");
        assertThrows(ValidationException.class, () -> service.processPayment(id, null));
    }

    @Test
    void cancelledOrderCannotBeConfirmedAndKeepsStock() {
        Order order = service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(5, 0));
        service.cancelOrder(order.getOrderId());
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertThrows(ValidationException.class, () -> service.confirmOrder(order.getOrderId()));
        assertThrows(ValidationException.class, () -> service.cancelOrder(order.getOrderId()));
        assertEquals(10, stock(para));
    }

    @Test
    void stockSoldToSomeoneElseBlocksConfirmationAndPayment() {
        Order first = service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(8, 0));
        Order second = service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(8, 0));
        service.confirmOrder(first.getOrderId());
        service.confirmOrder(second.getOrderId());
        assertTrue(service.processPayment(first.getOrderId(), new CashPayment(new BigDecimal("100"))).isSuccess());
        assertThrows(InsufficientStockException.class,
                () -> service.processPayment(second.getOrderId(), new CashPayment(new BigDecimal("100"))));
        assertEquals(2, stock(para), "never negative");
        assertEquals(OrderStatus.CONFIRMED, second.getStatus());
    }

    @Test
    void orderItemsCanBeChangedOnlyWhilePending() {
        Order order = service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(2, 1));
        assertTrue(order.removeItem(ibu.getMedicineId()));
        assertEquals(new BigDecimal("7.00"), order.getTotalAmount());
        service.confirmOrder(order.getOrderId());
        assertThrows(ValidationException.class, () -> order.removeItem(para.getMedicineId()));
        assertEquals(1, service.getPatientOrders(patient.getId()).size());
    }

    @Test
    void emptyOrderCannotBeConfirmed() {
        Order order = new Order(1, patient.getId(), pharmacy.getPharmacyId(), java.time.LocalDateTime.now());
        assertThrows(ValidationException.class, order::confirmOrder);
    }

    @Test
    void pharmacyUpdateInventoryRemovalAndPendingOrderEditingWork() {
        service.updatePharmacy(pharmacy.getPharmacyId(), "Updated Pharmacy", "99 New Rd", "+10000000999");
        assertEquals("Updated Pharmacy", pharmacy.getName());
        assertEquals("99 New Rd", pharmacy.getAddress());

        Order order = service.createOrder(patient.getId(), pharmacy.getPharmacyId(), cart(2, 0));
        service.addOrderItem(order.getOrderId(), ibu.getMedicineId(), 2);
        assertEquals(2, order.getOrderItems().size());
        assertEquals(new BigDecimal("17.50"), order.getTotalAmount());

        service.updateOrderItemQuantity(order.getOrderId(), para.getMedicineId(), 5);
        assertEquals(new BigDecimal("28.00"), order.getTotalAmount());
        assertThrows(InsufficientStockException.class,
                () -> service.updateOrderItemQuantity(order.getOrderId(), para.getMedicineId(), 11));

        service.removeOrderItem(order.getOrderId(), ibu.getMedicineId());
        assertEquals(new BigDecimal("17.50"), order.getTotalAmount());

        service.confirmOrder(order.getOrderId());
        assertThrows(ValidationException.class,
                () -> service.addOrderItem(order.getOrderId(), ibu.getMedicineId(), 1));
        assertThrows(ValidationException.class,
                () -> service.updateOrderItemQuantity(order.getOrderId(), para.getMedicineId(), 1));

        service.removeInventoryItem(pharmacy.getPharmacyId(), ibu.getMedicineId());
        assertTrue(pharmacy.searchMedicine(ibu.getMedicineId()).isEmpty());
        assertThrows(MedicineNotFoundException.class,
                () -> service.removeInventoryItem(pharmacy.getPharmacyId(), ibu.getMedicineId()));
    }
}
