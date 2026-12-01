// ============================================================================
// FILE: Receipt.java
// PURPOSE: This file contains TWO classes:
//   1. Receipt - represents a receipt for a ticket sale or a shop sale.
//                It works out the total, the GCT (tax), the change, and can
//                print itself nicely.
//   2. Money   - a small helper class for rounding money and calculating GCT.
// IMPORTANT: In KPFL, all prices ALREADY INCLUDE 15% GCT (General Consumption
// Tax, Jamaica's sales tax). So we never ADD tax on top; we work out how much
// tax is hidden INSIDE the price.
// ============================================================================

// --- IMPORTS ----------------------------------------------------------------
import java.util.ArrayList;   // Resizable list
import java.util.List;        // List type

/** Receipt for a ticket sale or a shop sale. All prices include GCT. */
public class Receipt {

    // ========================================================================
    // NESTED CLASS: Line
    // A class INSIDE another class. One Line = one row on the receipt
    // (e.g. "Home Shirt x2 @ 3500.00 = 7000.00").
    // 'static' means a Line can exist on its own without needing a Receipt object.
    // It is used by writing Receipt.Line.
    // ========================================================================
    public static class Line {

        // The details of one row. 'final' = set once in the constructor, never changed.
        private final String description;   // What was bought (e.g. product name)
        private final int quantity;         // How many were bought
        private final double unitPrice;     // Price of ONE item (GCT included)

        // CONSTRUCTOR: runs when we create a new Line, and stores the values given.
        // 'this.description' = the field, 'description' = the value passed in.
        public Line(String description, int quantity, double unitPrice) {
            this.description = description;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }

        // GETTERS: let other classes READ the private fields (but not change them).
        public String getDescription() { return description; }
        public int getQuantity() { return quantity; }
        public double getUnitPrice() { return unitPrice; }

        // Calculates the cost of this row: price per item x how many.
        // Rounded to 2 decimal places so we always have proper cents.
        public double getLineTotal() {
            return Money.round(unitPrice * quantity);
        }
    }

    // ========================================================================
    // FIELDS of the Receipt itself (all private and final = locked in once created)
    // ========================================================================
    private final String receiptNo;       // Unique receipt number (e.g. S0001 or T0001)
    private final List<Line> lines;       // All the rows on the receipt
    private final double total;           // what the customer pays (GCT included)
    private final double tax;             // GCT part of the total
    private final double subtotal;        // total minus GCT
    private final double payment;         // Money the customer handed over
    private final double change;          // Money given back to the customer

    // ------------------------------------------------------------------------
    // CONSTRUCTOR: builds the receipt and does ALL the calculations.
    // It also VALIDATES the payment. If the customer didn't pay enough, it
    // throws InsufficientPaymentException, so no invalid receipt is ever created.
    // ------------------------------------------------------------------------
    public Receipt(String receiptNo, List<Line> lines, double payment)
            throws InsufficientPaymentException {

        // STEP 1: Add up every line to get the sum of the sale.
        double sum = 0;
        for (Line l : lines) {
            sum = sum + l.getLineTotal();
        }

        // STEP 2: Round the sum to cents.
        double roundedTotal = Money.round(sum);

        // STEP 3: Check payment. If what they paid (rounded) is LESS than the
        // total, reject the sale with a clear message.
        // %.2f formats a number to 2 decimal places.
        if (Money.round(payment) < roundedTotal) {
            throw new InsufficientPaymentException(String.format(
                "Payment of $%.2f is less than the total of $%.2f", payment, roundedTotal));
        }

        // STEP 4: Payment is OK, so store everything.
        this.receiptNo = receiptNo;

        // Make our own COPY of the list so outside code can't change our lines later.
        this.lines = new ArrayList<>(lines);

        this.total = roundedTotal;

        // The GCT that is hidden inside the total (see Money.gctIncluded).
        this.tax = Money.gctIncluded(roundedTotal);

        // Subtotal = the price BEFORE tax = total minus the tax.
        this.subtotal = Money.round(roundedTotal - tax);

        this.payment = Money.round(payment);

        // Change = what they paid minus what they owed.
        this.change = Money.round(this.payment - roundedTotal);
    }

    // GETTERS: allow other classes to read the receipt details.
    public String getReceiptNo() { return receiptNo; }
    public List<Line> getLines() { return lines; }
    public double getSubtotal() { return subtotal; }
    public double getTax() { return tax; }
    public double getTotal() { return total; }
    public double getPayment() { return payment; }
    public double getChange() { return change; }

    // ------------------------------------------------------------------------
    // METHOD: toString
    // WHAT IT DOES: Turns the receipt into printable text.
    // @Override means we are replacing Java's default toString(), so
    // System.out.println(receipt) prints this neat layout.
    // ------------------------------------------------------------------------
    @Override
    public String toString() {
        // StringBuilder builds the long text piece by piece.
        StringBuilder sb = new StringBuilder();

        // Header with the receipt number.
        sb.append("=== KPFL RECEIPT ").append(receiptNo).append(" ===\n");

        // One formatted row per item. Format codes explained:
        //   %-22s = text, left-aligned, 22 characters wide
        //   x%-3d = 'x' then a whole number, left-aligned, 3 wide
        //   %9.2f = decimal, 2 places, right-aligned, 9 wide
        //   %10.2f = same but 10 wide
        //   %n    = new line
        // This keeps all the columns lined up.
        for (Line l : lines) {
            sb.append(String.format("%-22s x%-3d @ %9.2f = %10.2f%n",
                l.getDescription(), l.getQuantity(), l.getUnitPrice(), l.getLineTotal()));
        }

        // The totals section at the bottom of the receipt.
        sb.append(String.format("Subtotal:      %10.2f%n", subtotal));

        // GCT_RATE is 0.15, so x100 gives 15. %.0f shows it with no decimals.
        // "%%" prints a literal % sign.
        sb.append(String.format("GCT (%.0f%%):     %10.2f%n", Money.GCT_RATE * 100, tax));
        sb.append(String.format("TOTAL:         %10.2f%n", total));
        sb.append(String.format("Paid:          %10.2f%n", payment));
        sb.append(String.format("Change:        %10.2f%n", change));

        return sb.toString();
    }
}

// ============================================================================
// CLASS: Money
// PURPOSE: A "utility" class: a toolbox of money-related methods.
// It has no public class keyword because only one public class is allowed per
// file (Receipt is the public one). 'final' means no other class can extend it.
// ============================================================================
/** Money helpers. All KPFL prices already INCLUDE 15% GCT (see brief, section 2). */
final class Money {

    // GCT rate as a decimal: 15% = 0.15. A constant, so it can be changed in
    // ONE place if the tax rate ever changes.
    public static final double GCT_RATE = 0.15;

    // PRIVATE constructor: nobody can write "new Money()". It is a pure utility
    // class, with only static methods, so there is no reason to create objects.
    private Money() { }

    // ------------------------------------------------------------------------
    // METHOD: round
    // WHAT IT DOES: Rounds a number to 2 decimal places (cents).
    // HOW: multiply by 100 (1.239 -> 123.9), round to the nearest whole number
    // (124), then divide by 100 (1.24). 100.0 (not 100) keeps it a decimal division.
    // ------------------------------------------------------------------------
    public static double round(double v) { return Math.round(v * 100.0) / 100.0; }

    /** GCT contained inside a tax-inclusive total. */
    // ------------------------------------------------------------------------
    // METHOD: gctIncluded
    // WHAT IT DOES: Works out how much of a price is GCT, when the price
    // ALREADY includes it.
    // THE MATH: total = priceBeforeTax x 1.15
    //           so priceBeforeTax = total / 1.15
    //           and the tax = total - priceBeforeTax
    // EXAMPLE: total $115 -> before tax = 115/1.15 = $100 -> GCT = $15.
    // ------------------------------------------------------------------------
    public static double gctIncluded(double total) {
        return round(total - total / (1 + GCT_RATE));
    }
}
