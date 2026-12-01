// ============================================================================
// FILE: StadiumShop.java
// PURPOSE: This class is the "brain" of the stadium shop. It:
//   1. Stores the shop's products (the inventory)
//   2. Lets staff search, add and restock products
//   3. Processes sales (checks the cart, takes payment, lowers stock)
//   4. Keeps a history of every sale (receipts)
//   5. Prints reports (full inventory and low stock)
// ============================================================================

// --- IMPORTS: bring in the Java tools (classes) this file needs -------------
import java.util.ArrayList;      // A resizable list (like an array that can grow)
import java.util.LinkedHashMap;  // A key -> value map that REMEMBERS insertion order
import java.util.List;           // The List interface (the "type" we use for lists)
import java.util.Map;            // The Map interface (the "type" we use for key -> value pairs)

/** Manages inventory, sales, GCT and receipts for the stadium shop. */
public class StadiumShop {

    // A constant: if a product has this many items or fewer, it counts as "low stock".
    // public  = other classes can read it
    // static  = it belongs to the class itself, not to one particular shop object
    // final   = the value can never be changed after it is set
    public static final int LOW_STOCK_LIMIT = 5;

    // The inventory. Key = product ID (a String), Value = the Product object.
    // A Map lets us find any product instantly by its ID.
    // LinkedHashMap is used (instead of HashMap) so products print in the
    // same order they were added, which makes reports look neat and predictable.
    // 'private final' = only this class can touch it, and the map object itself
    // can never be replaced (but we can still add/remove things inside it).
    private final Map<String, Product> inventory = new LinkedHashMap<>();   // productId -> product

    // A list of every completed sale. Each sale is stored as a Receipt.
    // Used later to calculate total sales.
    private final List<Receipt> salesHistory = new ArrayList<>();

    // Counts how many sales have been completed. Used to create receipt numbers
    // like S0001, S0002, S0003...
    private int receiptCount = 0;

    // ------------------------------------------------------------------------
    // METHOD: addProduct
    // WHAT IT DOES: Adds a brand new product to the inventory.
    // 'throws InvalidDataException' means this method can raise that error,
    // and whoever calls it must be ready to handle it.
    // ------------------------------------------------------------------------
    public void addProduct(Product p) throws InvalidDataException {
        // Check if a product with this ID is already in the map.
        // We don't allow duplicate IDs because every ID must be unique.
        if (inventory.containsKey(p.getId())) {
            // Stop the method and report the problem to the caller.
            throw new InvalidDataException("Product id already exists: " + p.getId());
        }
        // ID is new, so store the product in the map: ID -> Product.
        inventory.put(p.getId(), p);
    }

    // ------------------------------------------------------------------------
    // METHOD: findById
    // WHAT IT DOES: Looks up ONE product using its exact ID.
    // Returns the Product, or null if no product has that ID.
    // ------------------------------------------------------------------------
    public Product findById(String id) {
        return inventory.get(id);   // map.get() returns null when the key isn't found
    }

    // ------------------------------------------------------------------------
    // METHOD: searchByName
    // WHAT IT DOES: Finds ALL products whose name contains the keyword.
    // Example: searching "shirt" finds "Home Shirt" and "T-Shirt".
    // The search ignores upper/lower case.
    // ------------------------------------------------------------------------
    public List<Product> searchByName(String keyword) {
        // Empty list that will hold the matches.
        List<Product> result = new ArrayList<>();

        // Loop through every product in the inventory (.values() = just the products, not the IDs).
        for (Product p : inventory.values()) {
            // Convert both the product name and the keyword to lowercase so
            // "SHIRT", "Shirt" and "shirt" all match each other.
            if (p.getName().toLowerCase().contains(keyword.toLowerCase())) {
                result.add(p);   // It matches, so add it to the results.
            }
        }
        return result;   // May be empty if nothing matched.
    }

    // ------------------------------------------------------------------------
    // METHOD: getAllProducts
    // WHAT IT DOES: Returns every product in the shop.
    // We return a COPY of the list (new ArrayList) so outside code can't
    // accidentally add/remove things from our real inventory. This is called
    // "defensive copying".
    // ------------------------------------------------------------------------
    public List<Product> getAllProducts() {
        return new ArrayList<>(inventory.values());
    }

    // ------------------------------------------------------------------------
    // METHOD: restock
    // WHAT IT DOES: Adds more stock to an existing product (a delivery arrived).
    // id  = which product, qty = how many new items to add.
    // ------------------------------------------------------------------------
    public void restock(String id, int qty) throws InvalidDataException {
        // Find the product.
        Product p = inventory.get(id);

        // If it doesn't exist we can't restock it, so report an error.
        if (p == null) {
            throw new InvalidDataException("Unknown product: " + id);
        }

        // Ask the Product object to increase its own stock count.
        p.addStock(qty);
    }

    /**
     * Completes a transaction. cart maps productId -> quantity.
     * Stock is only reduced after every check (quantity, stock, payment) has passed.
     */
    // ------------------------------------------------------------------------
    // METHOD: processSale
    // WHAT IT DOES: Handles a customer purchase from start to finish.
    // INPUTS:  cart    = Map of productId -> how many the customer wants
    //          payment = money the customer hands over
    // OUTPUT:  a Receipt for the sale
    // KEY IDEA: Validate EVERYTHING first, and only change the stock at the
    // very end. That way, if anything fails, nothing is half-changed.
    // ------------------------------------------------------------------------
    public Receipt processSale(Map<String, Integer> cart, double payment) throws LeagueException {

        // CHECK 1: The cart can't be missing (null) or empty.
        if (cart == null || cart.isEmpty()) {
            throw new InvalidDataException("Cart is empty");
        }

        // This list will become the individual rows (lines) on the receipt.
        List<Receipt.Line> lines = new ArrayList<>();

        // Go through each product ID in the cart (keySet() = all the IDs).
        for (String id : cart.keySet()) {

            // Look up the product for this ID.
            Product p = inventory.get(id);

            // CHECK 2: The product must exist in the shop.
            if (p == null) {
                throw new InvalidDataException("Unknown product: " + id);
            }

            // How many of this product does the customer want?
            int qty = cart.get(id);

            // CHECK 3: Quantity must be positive (no zero or negative amounts).
            if (qty <= 0) {
                throw new InvalidDataException("Quantity must be greater than zero for " + p.getName());
            }

            // CHECK 4: We must have enough in stock to give them what they asked for.
            if (qty > p.getStock()) {
                throw new InsufficientStockException("Only " + p.getStock() + " of '"
                    + p.getName() + "' in stock, requested " + qty);
            }

            // All checks passed for this item, so make a receipt line:
            // (product name, quantity, price per item).
            lines.add(new Receipt.Line(p.getName(), qty, p.getPrice()));
        }

        // Build the receipt. Its constructor adds up the total and checks the
        // payment (CHECK 5). If the payment is too low it throws
        // InsufficientPaymentException and we stop here WITHOUT touching stock.
        // String.format("S%04d", n) makes numbers like S0001: 'S' + the number
        // padded with zeros to 4 digits. We use receiptCount + 1 to get the NEXT number.
        Receipt receipt = new Receipt(String.format("S%04d", receiptCount + 1), lines, payment);

        // Every check passed, so the sale is now official. Increase the counter.
        receiptCount++;

        // NOW (and only now) reduce the stock for each item bought.
        for (String id : cart.keySet()) {
            inventory.get(id).reduceStock(cart.get(id));
        }

        // Save the receipt in the sales history for reports.
        salesHistory.add(receipt);

        // Give the receipt back to the caller so it can be printed.
        return receipt;
    }

    // ------------------------------------------------------------------------
    // METHOD: totalSales
    // WHAT IT DOES: Adds up the total of every receipt (money earned so far).
    // ------------------------------------------------------------------------
    public double totalSales() {
        double total = 0;   // Running total, starts at zero.

        // Go through every receipt and add its total to the running total.
        for (Receipt r : salesHistory) {
            total = total + r.getTotal();
        }

        // Round to 2 decimal places (cents) to avoid floating point errors
        // like 10.100000000000001.
        return Money.round(total);
    }

    /** Report: every product plus a sales summary. */
    // ------------------------------------------------------------------------
    // METHOD: inventoryReport
    // WHAT IT DOES: Builds a text report listing every product, followed by
    // a sales summary (number of sales and total money).
    // ------------------------------------------------------------------------
    public String inventoryReport() {
        // StringBuilder is an efficient way to build a long String piece by piece.
        // "\n" means "start a new line".
        StringBuilder sb = new StringBuilder("--- SHOP INVENTORY REPORT ---\n");

        // Add one line per product. append(p) uses the Product's toString() method.
        for (Product p : inventory.values()) {
            sb.append(p).append("\n");
        }

        // Add the summary line.
        // %d = whole number, %.2f = decimal with 2 places, %n = new line.
        sb.append(String.format("Sales so far: %d transaction(s), $%.2f (GCT included)%n",
            salesHistory.size(), totalSales()));

        // Convert the builder into a normal String and return it.
        return sb.toString();
    }

    /** Report: products at or below the low-stock limit. */
    // ------------------------------------------------------------------------
    // METHOD: lowStockReport
    // WHAT IT DOES: Lists only the products that are running low (5 or fewer),
    // so staff know what to reorder.
    // ------------------------------------------------------------------------
    public String lowStockReport() {
        // Heading that also shows the limit being used.
        StringBuilder sb = new StringBuilder("--- LOW STOCK (" + LOW_STOCK_LIMIT + " or fewer) ---\n");

        for (Product p : inventory.values()) {
            // Only include products at or below the limit.
            if (p.getStock() <= LOW_STOCK_LIMIT) {
                sb.append(p).append("\n");
            }
        }
        return sb.toString();
    }
}
