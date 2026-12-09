package group8.resort.domain;

import group8.resort.integration.payment.PaymentDependencies;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class Payment {
    private int paymentID;
    private int bookingID;
    private double amount;
    private String paymentMethod;
    private boolean isProcessed;

    public Payment(int paymentID, int bookingID, double amount, String paymentMethod) {
        this.paymentID = paymentID;
        this.bookingID = bookingID;
        this.amount = amount;
        this.paymentMethod = paymentMethod;
        this.isProcessed = false;
    }

    public boolean processPayment() throws IllegalArgumentException {
        if (!Double.isFinite(amount)) {
            throw new IllegalArgumentException("Enter a valid payment amount.");
        }
        BigDecimal expected = PaymentDependencies.bookingAmountLookup().findAmount(bookingID);
        if (expected.compareTo(BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP)) != 0) {
            throw new IllegalArgumentException("Amount must equal the stored booking total.");
        }
        if (!"Alipay".equals(paymentMethod) && !"Wechat".equals(paymentMethod)) {
            throw new IllegalArgumentException("Select Alipay or Wechat.");
        }
        if (!isProcessed) {
            isProcessed = PaymentDependencies.simulator().process(paymentMethod);
        }
        return isProcessed;
    }

    public boolean isProcessed() {
        return isProcessed;
    }

    public double getAmount() {
        return amount;
    }
}
