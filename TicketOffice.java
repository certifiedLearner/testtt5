// ============================================================================
// FILE: TicketOffice.java
// PURPOSE: This file contains THREE things:
//   1. TicketOffice   - sells tickets for matches, makes sure the stadium is
//                       never oversold, and produces sales reports.
//   2. Ticket         - represents ONE individual ticket that was sold.
//   3. TicketCategory - an enum listing ticket types (GENERAL, VIP, STUDENT)
//                       and how much each one costs compared to the base price.
// ============================================================================

// --- IMPORTS ----------------------------------------------------------------
import java.time.LocalDateTime;              // Represents a date AND time (e.g. 2026-11-30 14:30)
import java.time.format.DateTimeFormatter;   // Controls how a date/time is displayed as text
import java.util.ArrayList;                  // Resizable list
import java.util.HashMap;                    // Fast key -> value map (no guaranteed order)
import java.util.List;                       // List type
import java.util.Map;                        // Map type

/** Sells tickets and enforces stadium seating capacity. */
public class TicketOffice {

    // The pattern used to show the purchase time: year-month-day hour:minute.
    // Example output: "2026-11-30 14:30". HH = 24-hour clock, mm = minutes.
    // 'static final' = one shared, unchangeable formatter for the whole class.
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // All the matches that tickets can be sold for.
    // Key = fixture ID (String), Value = the Fixtures object (the match details).
    private final Map<String, Fixtures> matches = new HashMap<>();

    // Every ticket that has been sold so far, across all matches.
    private final List<Ticket> tickets = new ArrayList<>();

    // ------------------------------------------------------------------------
    // METHOD: registerFixture
    // WHAT IT DOES: Tells the ticket office about a match, so tickets can be
    // sold for it. The fixture already exists in the league; we just register it.
    // ------------------------------------------------------------------------
    /** Registers an existing league fixture. */
    public void registerFixture(Fixtures fixture)
            throws InvalidDataException {

        // Reject if the fixture is missing (null) OR fails its own validation check.
        // The "||" is short-circuit: if fixture is null, validateFixture() is never
        // called, which avoids a crash (NullPointerException).
        if (fixture == null || !fixture.validateFixture()) {
            throw new InvalidDataException("Invalid fixture");
        }

        // Get the unique ID of this fixture.
        String id = fixture.getFixtureID();

        // Don't allow the same fixture to be registered twice.
        if (matches.containsKey(id)) {
            throw new InvalidDataException(
                    "Fixture already registered: " + id);
        }

        // All good, so save it.
        matches.put(id, fixture);
    }

    // ------------------------------------------------------------------------
    // METHOD: ticketsSold
    // WHAT IT DOES: Counts how many tickets have been sold for ONE match.
    // ------------------------------------------------------------------------
    /** Counts tickets sold for a particular fixture. */
    public int ticketsSold(String fixtureId) {
        int count = 0;   // Starts at zero.

        // Look at every ticket sold; if it belongs to this fixture, count it.
        for (Ticket t : tickets) {
            if (t.getFixtureId().equals(fixtureId)) {
                count++;
            }
        }

        return count;
    }

    // ------------------------------------------------------------------------
    // METHOD: seatsRemaining
    // WHAT IT DOES: Calculates how many seats are still available.
    // FORMULA: stadium capacity - tickets already sold.
    // ------------------------------------------------------------------------
    /** Returns the remaining seating capacity. */
    public int seatsRemaining(String fixtureId)
            throws InvalidDataException {

        // Find the match.
        Fixtures fixture = matches.get(fixtureId);

        // If we don't know this match, we can't calculate anything.
        if (fixture == null) {
            throw new InvalidDataException(
                    "Unknown fixture: " + fixtureId);
        }

        // fixture -> its stadium -> that stadium's capacity, minus tickets sold.
        return fixture.getStadium().getCapacity()
                - ticketsSold(fixtureId);
    }

    // ------------------------------------------------------------------------
    // METHOD: getMatchName
    // WHAT IT DOES: Builds a friendly name like "Team A vs Team B".
    // 'private' = only used inside this class (a helper method).
    // ------------------------------------------------------------------------
    /** Creates a readable match name. */
    private String getMatchName(Fixtures fixture) {
        return fixture.getHomeTeam().getTeamName()
                + " vs "
                + fixture.getAwayTeam().getTeamName();
    }

    /**
     * Sells tickets.
     * No tickets are issued unless capacity and payment checks pass.
     */
    // ------------------------------------------------------------------------
    // METHOD: sellTickets
    // WHAT IT DOES: The main method of this class. Sells one or more tickets.
    // INPUTS:
    //   fixtureId   = which match
    //   spectatorId = who is buying
    //   category    = GENERAL, VIP or STUDENT
    //   qty         = how many tickets
    //   basePrice   = starting price before the category multiplier
    //   payment     = money handed over
    // OUTPUT: a Receipt.
    // FLOW: validate inputs -> check seats -> work out price -> create the
    // receipt (checks payment) -> ONLY THEN create the actual tickets.
    // ------------------------------------------------------------------------
    public Receipt sellTickets(
            String fixtureId,
            String spectatorId,
            TicketCategory category,
            int qty,
            double basePrice,
            double payment) throws LeagueException {

        // ---------- INPUT VALIDATION (reject bad data early) ----------

        // Fixture ID can't be missing or blank. trim() removes spaces at the
        // ends, so "   " counts as empty.
        if (fixtureId == null || fixtureId.trim().isEmpty()) {
            throw new InvalidDataException("Fixture ID is required");
        }

        // Spectator ID can't be missing or blank.
        if (spectatorId == null || spectatorId.trim().isEmpty()) {
            throw new InvalidDataException("Spectator ID is required");
        }

        // A category must be chosen.
        if (category == null) {
            throw new InvalidDataException("Ticket category is required");
        }

        // Must buy at least one ticket.
        if (qty <= 0) {
            throw new InvalidDataException(
                    "Ticket quantity must be greater than zero");
        }

        // Price must be a real number (not NaN or Infinity) and not negative.
        // Double.isFinite() returns false for NaN and infinity.
        if (!Double.isFinite(basePrice) || basePrice < 0) {
            throw new InvalidDataException("Invalid ticket price");
        }

        // ---------- CAPACITY CHECK ----------

        // How many seats are left? (This also confirms the fixture exists.)
        int remaining = seatsRemaining(fixtureId);

        // If they want more tickets than seats left, refuse the sale.
        if (qty > remaining) {
            throw new CapacityExceededException(
                    "Only " + remaining + " seat(s) left for fixture "
                    + fixtureId + ", requested " + qty);
        }

        // Get the match details (we know it exists from the check above).
        Fixtures fixture = matches.get(fixtureId);

        // ---------- PRICING ----------

        // Price for ONE ticket = base price x category multiplier.
        // e.g. VIP costs 2.5 times the base price.
        double unitPrice = category.priceFor(basePrice);

        // ---------- BUILD THE RECEIPT ----------

        // A receipt can have several lines; here there is just one line:
        // "<CATEGORY> ticket (<fixtureId>)  x qty  @ unitPrice".
        List<Receipt.Line> lines = new ArrayList<>();

        lines.add(new Receipt.Line(
                category + " ticket (" + fixtureId + ")",
                qty,
                unitPrice));

        // Creating the Receipt automatically checks the payment. If the
        // payment is too small it throws an exception RIGHT HERE, before any
        // tickets are created. That's how we make sure nobody gets tickets
        // without paying.
        Receipt receipt = new Receipt(
                nextReceiptNo(),
                lines,
                payment);

        // Record the exact time of purchase as text, using our formatter.
        String purchasedAt =
                LocalDateTime.now().format(TIME_FORMAT);

        // ---------- ISSUE THE TICKETS ----------

        // Make one Ticket object for every ticket purchased.
        for (int i = 0; i < qty; i++) {

            // Each ticket gets its own unique ID (e.g. TK00001).
            String ticketId = nextTicketId();

            Ticket ticket = new Ticket(
                    ticketId,
                    fixtureId,
                    getMatchName(fixture),                          // "Home vs Away"
                    fixture.getMatchDate().toString() + " "
                            + fixture.getKickOffTime().toString(),  // match date + kick-off time
                    fixture.getStadium().getStadiumName(),          // where it's played
                    spectatorId.trim(),                             // who bought it
                    category,
                    unitPrice,
                    receipt.getReceiptNo(),                         // links ticket to its receipt
                    purchasedAt);

            // Save the ticket in our list of sold tickets.
            tickets.add(ticket);
        }

        // Give the receipt back so it can be printed.
        return receipt;
    }

    // ------------------------------------------------------------------------
    // METHOD: nextTicketId
    // WHAT IT DOES: Finds the next unused ticket ID: TK00001, TK00002, ...
    // HOW: Start at 1, build the ID, check if any ticket already uses it. If
    // not, use it. If so, try the next number.
    // %05d = whole number padded with zeros to 5 digits.
    // ------------------------------------------------------------------------
    /** Generates a ticket ID that does not already exist. */
    private String nextTicketId() {

        int number = 1;   // Start counting from 1.

        // 'while (true)' loops forever until we 'return' from inside it.
        while (true) {
            String id = String.format("TK%05d", number);

            // Assume the ID is free until we find a ticket using it.
            boolean exists = false;

            for (Ticket t : tickets) {
                if (t.getTicketId().equals(id)) {
                    exists = true;
                    break;   // No need to keep searching, it's taken.
                }
            }

            // Not used by anyone, so it's safe to return.
            if (!exists) {
                return id;
            }

            // It was taken, so try the next number.
            number++;
        }
    }

    // ------------------------------------------------------------------------
    // METHOD: nextReceiptNo
    // WHAT IT DOES: Same idea as nextTicketId, but for receipt numbers:
    // T0001, T0002, ... ('T' for Ticket receipts; shop receipts use 'S').
    // It checks the receipt number stored on each existing ticket.
    // ------------------------------------------------------------------------
    /** Generates a receipt number that does not already exist. */
    private String nextReceiptNo() {

        int number = 1;

        while (true) {
            String receiptNo = String.format("T%04d", number);

            boolean exists = false;

            for (Ticket t : tickets) {
                if (t.getReceiptNo().equals(receiptNo)) {
                    exists = true;
                    break;
                }
            }

            if (!exists) {
                return receiptNo;
            }

            number++;
        }
    }

    // ------------------------------------------------------------------------
    // METHOD: getAllTickets
    // WHAT IT DOES: Returns all tickets sold. Returns a COPY so outside code
    // can't change our real list (defensive copying).
    // ------------------------------------------------------------------------
    /** Returns a copy of all tickets. */
    public List<Ticket> getAllTickets() {
        return new ArrayList<>(tickets);
    }

    // ------------------------------------------------------------------------
    // METHOD: getTicketsForReceipt
    // WHAT IT DOES: Finds all tickets that were bought on ONE receipt.
    // (A customer buying 3 tickets gets 3 tickets under 1 receipt number.)
    // ------------------------------------------------------------------------
    /** Returns tickets belonging to a particular receipt. */
    public List<Ticket> getTicketsForReceipt(String receiptNo) {

        List<Ticket> result = new ArrayList<>();

        for (Ticket t : tickets) {
            if (t.getReceiptNo().equals(receiptNo)) {
                result.add(t);
            }
        }

        return result;
    }

    // ------------------------------------------------------------------------
    // METHOD: restoreTicket
    // WHAT IT DOES: Puts a ticket back into the system, for example when
    // loading previously saved data from a file when the program starts.
    // It skips duplicates and still protects stadium capacity.
    // ------------------------------------------------------------------------
    /** Restores tickets from saved data, avoiding duplicate IDs. */
    public void restoreTicket(Ticket t)
            throws InvalidDataException {

        // Can't restore nothing.
        if (t == null) {
            throw new InvalidDataException("Ticket cannot be null");
        }

        // The ticket's match must be a registered fixture.
        Fixtures fixture = matches.get(t.getFixtureId());

        if (fixture == null) {
            throw new InvalidDataException(
                    "Unknown fixture: " + t.getFixtureId());
        }

        // If a ticket with the same ID is already loaded, quietly do nothing
        // (return) so we never end up with duplicates.
        for (Ticket existing : tickets) {
            if (existing.getTicketId().equals(t.getTicketId())) {
                return;
            }
        }

        // If the stadium is already full, we can't add another ticket.
        if (ticketsSold(t.getFixtureId())
                >= fixture.getStadium().getCapacity()) {

            throw new InvalidDataException(
                    "Restoring ticket would exceed stadium capacity");
        }

        // Everything is fine, so add the ticket.
        tickets.add(t);
    }

    // ------------------------------------------------------------------------
    // METHOD: attendanceReport
    // WHAT IT DOES: Makes a text report with one line per match showing:
    // fixture ID, match name, tickets sold / capacity, % full, and revenue.
    // ------------------------------------------------------------------------
    /** Report: attendance and revenue per match. */
    public String attendanceReport() {

        StringBuilder sb =
                new StringBuilder("--- TICKET SALES REPORT ---\n");

        // Go through every registered match.
        for (Fixtures fixture : matches.values()) {

            // Add up the price of every ticket sold for THIS match.
            double revenue = 0;

            for (Ticket t : tickets) {
                if (t.getFixtureId().equals(
                        fixture.getFixtureID())) {

                    revenue += t.getPrice();
                }
            }

            // How many were sold, and how many seats does the stadium have?
            int sold = ticketsSold(fixture.getFixtureID());
            int capacity = fixture.getStadium().getCapacity();

            // Percentage full: 100 x sold / capacity. 100.0 forces decimal
            // division (otherwise whole-number division would drop the decimals).
            double percentage =
                    100.0 * sold / capacity;

            // One formatted line per match:
            //   %-8s  = text, left-aligned, 8 wide
            //   %-28s = text, left-aligned, 28 wide
            //   %d    = whole number
            //   %.0f  = decimal with no places; %%  prints a '%' sign
            //   %.2f  = money with 2 decimals
            sb.append(String.format(
                    "%-8s %-28s sold %d/%d (%.0f%% full) revenue $%.2f%n",
                    fixture.getFixtureID(),
                    getMatchName(fixture),
                    sold,
                    capacity,
                    percentage,
                    Money.round(revenue)));
        }

        return sb.toString();
    }

    // ------------------------------------------------------------------------
    // METHOD: ticketListReport
    // WHAT IT DOES: Lists every ticket sold, one per line.
    // ------------------------------------------------------------------------
    /** Report: every ticket sold. */
    public String ticketListReport() {

        StringBuilder sb =
                new StringBuilder("--- TICKETS SOLD ---\n");

        // Friendly message when nothing has been sold.
        if (tickets.isEmpty()) {
            sb.append("No tickets sold yet.\n");
        }

        // Add each ticket (uses Ticket's toString()).
        for (Ticket t : tickets) {
            sb.append(t).append("\n");
        }

        return sb.toString();
    }
}


// ============================================================================
// CLASS: Ticket
// PURPOSE: Represents ONE individual match ticket (one seat, one person).
// All fields are final, so a ticket can never be altered after it's created.
// ============================================================================
/** Represents one individual match ticket. */
class Ticket {

    // The information stored on every ticket:
    private final String ticketId;        // Unique ID, e.g. TK00001
    private final String fixtureId;       // Which match this ticket is for
    private final String matchName;       // e.g. "Team A vs Team B"
    private final String matchDateTime;   // Date and kick-off time as text
    private final String stadiumName;     // Where the match is being played
    private final String spectatorId;     // Who the ticket belongs to
    private final TicketCategory category;// GENERAL / VIP / STUDENT
    private final double price;           // What was paid for this ticket
    private final String receiptNo;       // The receipt this ticket belongs to
    private final String purchasedAt;     // When it was bought

    // ------------------------------------------------------------------------
    // CONSTRUCTOR: creates a ticket AFTER validating all the data, so an
    // invalid ticket can never exist.
    // ------------------------------------------------------------------------
    public Ticket(
            String ticketId,
            String fixtureId,
            String matchName,
            String matchDateTime,
            String stadiumName,
            String spectatorId,
            TicketCategory category,
            double price,
            String receiptNo,
            String purchasedAt) throws InvalidDataException {

        // Each checkField call makes sure the text is not null/blank, and
        // throws InvalidDataException with the field name if it is.
        FileManager.checkField(ticketId, "Ticket ID");
        FileManager.checkField(fixtureId, "Fixture ID");
        FileManager.checkField(matchName, "Match name");
        FileManager.checkField(matchDateTime, "Match date and time");
        FileManager.checkField(stadiumName, "Stadium name");
        FileManager.checkField(spectatorId, "Spectator ID");
        FileManager.checkField(receiptNo, "Receipt number");
        FileManager.checkField(purchasedAt, "Purchase date");

        // Category is not text, so we check it ourselves.
        if (category == null) {
            throw new InvalidDataException(
                    "Ticket category is required");
        }

        // Price must be a real, non-negative number.
        if (!Double.isFinite(price) || price < 0) {
            throw new InvalidDataException("Invalid ticket price");
        }

        // Data is valid, so store it. trim() removes any accidental spaces
        // at the start/end of the text.
        this.ticketId = ticketId.trim();
        this.fixtureId = fixtureId.trim();
        this.matchName = matchName.trim();
        this.matchDateTime = matchDateTime.trim();
        this.stadiumName = stadiumName.trim();
        this.spectatorId = spectatorId.trim();
        this.category = category;
        this.price = Money.round(price);   // Keep to 2 decimal places.
        this.receiptNo = receiptNo.trim();
        this.purchasedAt = purchasedAt.trim();
    }

    // GETTERS: read-only access to each field.
    public String getTicketId() { return ticketId; }
    public String getFixtureId() { return fixtureId; }
    public String getMatchName() { return matchName; }
    public String getMatchDateTime() { return matchDateTime; }
    public String getStadiumName() { return stadiumName; }
    public String getSpectatorId() { return spectatorId; }
    public TicketCategory getCategory() { return category; }
    public double getPrice() { return price; }
    public String getReceiptNo() { return receiptNo; }
    public String getPurchasedAt() { return purchasedAt; }

    // ------------------------------------------------------------------------
    // METHOD: toFileLine
    // WHAT IT DOES: Converts the ticket to ONE line of text for saving in a
    // file, with each field separated by a separator character (defined in
    // FileManager). This line can be read back later to restore the ticket.
    // ------------------------------------------------------------------------
    /** Converts ticket information into a file record. */
    public String toFileLine() {

        String sep = FileManager.SEPARATOR;

        // Join all fields in a fixed order using the separator.
        return ticketId + sep
                + fixtureId + sep
                + matchName + sep
                + matchDateTime + sep
                + stadiumName + sep
                + spectatorId + sep
                + category + sep
                + price + sep
                + receiptNo + sep
                + purchasedAt;
    }

    // ------------------------------------------------------------------------
    // METHOD: toString
    // WHAT IT DOES: A readable, human-friendly version of the ticket, used
    // when printing reports. Fields are separated by " | ".
    // %s = text, %.2f = money with 2 decimals.
    // ------------------------------------------------------------------------
    @Override
    public String toString() {

        return String.format(
                "%s | %s %s | %s | %s | spectator %s | %s | $%.2f | receipt %s | %s",
                ticketId,
                fixtureId,
                matchName,
                matchDateTime,
                stadiumName,
                spectatorId,
                category,
                price,
                receiptNo,
                purchasedAt);
    }
}


// ============================================================================
// ENUM: TicketCategory
// PURPOSE: An enum is a fixed list of allowed values. Only these three ticket
// types can ever exist, which prevents typos like "Vip" or "general".
// Each one carries a price MULTIPLIER:
//   GENERAL = 1.0  (normal price)
//   VIP     = 2.5  (2.5x the normal price)
//   STUDENT = 0.5  (half price)
// ============================================================================
/** Ticket categories and their price multipliers. */
enum TicketCategory {

    // The three allowed values. The number in brackets is passed to the
    // constructor below.
    GENERAL(1.0),
    VIP(2.5),
    STUDENT(0.5);

    // The multiplier for this category.
    private final double multiplier;

    // Constructor: runs once for each value above and stores its multiplier.
    TicketCategory(double multiplier) {
        this.multiplier = multiplier;
    }

    // ------------------------------------------------------------------------
    // METHOD: priceFor
    // WHAT IT DOES: Given a base price, returns the price for this category.
    // EXAMPLE: base price $2000 -> VIP.priceFor(2000) = $5000.00
    // ------------------------------------------------------------------------
    public double priceFor(double basePrice) {
        return Money.round(basePrice * multiplier);
    }
}
