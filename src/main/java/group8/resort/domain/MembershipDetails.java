package group8.resort.domain;
import java.time.LocalDate;
import java.math.BigDecimal;
public record MembershipDetails(boolean active, LocalDate startDate, long paidNights) {
    public MembershipDetails(boolean active, LocalDate startDate) { this(active, startDate, 0); }
    public String tierName() { return !active ? "Not a member" : paidNights >= 25 ? "Gold Elite" : paidNights >= 10 ? "Silver Elite" : "Member"; }
    public int discountPercent() { return !active ? 0 : paidNights >= 25 ? 20 : paidNights >= 10 ? 15 : 10; }
    public BigDecimal discountFactor() { return BigDecimal.valueOf(100 - discountPercent(), 2); }
    public long nightsToNextTier() { return paidNights >= 25 ? 0 : (paidNights >= 10 ? 25 : 10) - paidNights; }
    public String nextTierName() { return paidNights >= 10 ? "Gold Elite" : "Silver Elite"; }
}
