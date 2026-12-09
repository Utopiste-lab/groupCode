package group8.resort.integration.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LocalPaymentSimulator implements PaymentSimulator {
    private final boolean success;

    public LocalPaymentSimulator(@Value("${resort.payment.success}") boolean success) {
        this.success = success;
    }

    @Override
    public boolean process(String method) {
        if (!"Alipay".equals(method) && !"Wechat".equals(method)) {
            throw new IllegalArgumentException("Select Alipay or Wechat.");
        }
        return success;
    }
}
